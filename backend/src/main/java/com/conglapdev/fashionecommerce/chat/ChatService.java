package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.*;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.util.function.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ChatService {
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(ChatService.class);
    public record Answer(ChatContracts.Result result, ChatContracts.Session session,boolean degraded) {
        public Answer(ChatContracts.Result result,ChatContracts.Session session){this(result,session,false);}
    }
    private record Understanding(State state,List<ChatModel.Call> calls,Search searchPlan) {}
    private static final class Progress {
        State checkpoint;
        Search searchPlan=new Search(List.of(),List.of(),null);
        boolean productsRead;
        boolean catalogRead;
        boolean completed;
        boolean consultationStarted;
        void searched(Search plan,AiCatalogTools.Page page) {
            searchPlan=new Search(plan.keywords(),plan.categorySlugs(),null);
            productsRead|=!page.products().isEmpty();
            catalogRead=true;
        }
    }
    private final ChatModel model;
    private final ChatCatalogReader catalog;
    private final ChatInventoryReader inventory;
    private final ChatRecommendationReader recommendation;
    private final AiNeedReducer reducer;
    private final AiFactGuard guard;
    private final AiVerifiedRenderer renderer;
    private final ObjectMapper json;
    public ChatService(ChatModel model,ChatCatalogReader catalog,ChatInventoryReader inventory,ChatRecommendationReader recommendation,
                        AiNeedReducer reducer,AiFactGuard guard,AiVerifiedRenderer renderer,ObjectMapper json) {
        this.model=model;this.catalog=catalog;this.inventory=inventory;this.recommendation=recommendation;
        this.reducer=reducer;this.guard=guard;this.renderer=renderer;this.json=json.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
    public ChatService.Answer answer(UUID userId,ChatContracts.Request request,ChatContracts.Session session,Consumer<String> status,BooleanSupplier cancelled) {
        check(cancelled);status.accept("Mình đang xem yêu cầu của bạn…");
        if(session.aiState()==null&&!session.messages().isEmpty())throw RedisChatSessionStore.error(HttpStatus.CONFLICT,"CHAT_SESSION_UPGRADE_REQUIRED");
        State old=session.aiState()==null?State.empty():session.aiState();
        Patch command=command(request,session,old);
        if(command!=null&&!"NONE".equals(command.questionCode())) {
            var state=reducer.apply(old,command,request.message());
            return finish(request,session,state,new AiCatalogTools(catalog,inventory,state,List.of()),emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,command.questionCode()));
        }
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(50);
        var progress=new Progress();
        // Leave time for a fresh guarded DB result before the controller's 50-second deadline.
        long providerDeadline=deadline-java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
        try {
            if(model instanceof ChatProviderRegistry registry)
                return registry.execute(request.turnId(),cancelled,providerDeadline,candidate->answerUsing(candidate,userId,request,session,status,cancelled,providerDeadline,progress));
            return answerUsing(model,userId,request,session,status,cancelled,providerDeadline,progress);
        } catch(RuntimeException failure) {
            check(cancelled);
            boolean finalFormatFailure=failure instanceof ChatRejectedToolCalls rejected&&rejected.finalResponseFormatFailure()
                    &&progress.checkpoint!=null&&(progress.catalogRead&&progress.consultationStarted||progress.checkpoint.lastIntent()==Intent.ADVICE);
            if(progress.completed||!ChatProviderRegistry.recoverable(failure)&&!finalFormatFailure)throw failure;
            if(progress.checkpoint==null&&command!=null) {
                progress.checkpoint=reducer.apply(old,command,request.message());
                if(command.operation()==Operation.EXPAND_MORE)progress.checkpoint=moreState(progress.checkpoint);
            }
            if(progress.checkpoint!=null&&System.nanoTime()<deadline&&
                    (Set.of(Intent.GREETING,Intent.ADVICE,Intent.SIZE_GUIDANCE).contains(progress.checkpoint.lastIntent())||!shoppingTargetKnown(progress.checkpoint)||!"NONE".equals(progress.checkpoint.pendingQuestion()))) {
                var state=progress.checkpoint;
                var answer=finish(request,session,state,tools(userId,request,state),emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,shoppingTargetKnown(state)?state.pendingQuestion():"ASK_NEED"));
                check(cancelled);return new Answer(answer.result(),answer.session(),true);
            }
            if(progress.checkpoint==null||command==null&&(!(progress.productsRead||progress.catalogRead)||!progress.consultationStarted))throw failure;
            if(!Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK,Intent.COMPARE,Intent.OUTFIT,Intent.RESTORE).contains(progress.checkpoint.lastIntent())||!"NONE".equals(progress.checkpoint.pendingQuestion()))throw failure;
            if(System.nanoTime()>=deadline)throw failure;
            return degrade(userId,request,session,progress,status,cancelled,deadline,failure);
        }
    }

    private Answer answerUsing(ChatModel model,UUID userId,ChatContracts.Request request,ChatContracts.Session session,
                               Consumer<String> status,BooleanSupplier cancelled,long deadline,Progress progress) {
        check(cancelled);
        State old=session.aiState()==null?State.empty():session.aiState();
        Patch command=command(request,session,old);
        boolean resumed=progress.checkpoint!=null;
        State prepared=resumed?progress.checkpoint:command==null?old:reducer.apply(old,command,request.message());
        if(!resumed&&command!=null&&command.operation()==Operation.EXPAND_MORE)prepared=moreState(prepared);
        if(command!=null)progress.checkpoint=prepared;
        AiCatalogTools resumedTools=null;AiCatalogTools.Page resumedPage=null;
        if(resumed&&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK,Intent.COMPARE,Intent.OUTFIT,Intent.RESTORE).contains(prepared.lastIntent())&&"NONE".equals(prepared.pendingQuestion())) {
            check(cancelled);status.accept("Mình đang kiểm tra lại các mẫu cho bạn…");
            resumedTools=tools(userId,request,prepared);resumedPage=resumedTools.search(progress.searchPlan);progress.searched(progress.searchPlan,resumedPage);
        }
        var input=new LinkedHashMap<String,Object>();
        var stateInput=modelState(prepared);
        if(resumed)((com.fasterxml.jackson.databind.node.ObjectNode)stateInput).remove("views");
        input.put("_turnId",request.turnId());input.put("state",stateInput);input.put("stateSemantics","COMPLETE_SNAPSHOT_OMITTED_FIELDS_UNSET");
        input.put("understoodByServer",resumed||command!=null);input.put("message",request.message());
        if(!resumed)input.put("conversation",session.messages());
        if(!resumed&&command==null)input.put("catalogFacets",catalog.facets());
        input.put("presentationMode","GROUNDED_NATURAL_LANGUAGE");
        if(resumedPage!=null)input.put("currentShopEvidence",Map.of("data",resumedPage,"instruction","Server-validated need is final. Use this fresh evidence; finish directly if sufficient. Never call understand_turn."));
        try(var turn=model.open(input,cancelled,deadline)) {
            State state;
            Understanding understood=null;
            if(resumed||command!=null)state=prepared;
            else {
                try {understood=understand(turn,old,request.message(),request.turnId());state=understood.state();progress.checkpoint=state;
                    if(understood.searchPlan()!=null)progress.searchPlan=understood.searchPlan();}
                catch(AiNeedReducer.ReferenceException ambiguity) {
                    return completed(turn,progress,finish(request,session,old,new AiCatalogTools(catalog,inventory,old,List.of()),emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,"ASK_REFERENCE")));
                }
            }
            var tools=resumedTools!=null?resumedTools:tools(userId,request,state);
            log.info("Chat need turnId={} revision={} intent={} expanding={} type={} audience={} sort={} scope={} requirementKeys={}",request.turnId(),state.revision(),state.lastIntent(),state.expanding(),state.need().productType(),state.need().gender(),state.need().sort(),state.need().resultScope(),state.need().textRequirements().stream().map(TextRequirement::key).toList());
            if(state.lastIntent()==Intent.SIZE_GUIDANCE)
                return completed(turn,progress,finish(request,session,state,tools,emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,"ASK_NEED")));
            if(conflict(state.need()))return completed(turn,progress,finish(request,session,state,tools,emptyResponse(ChatContracts.Outcome.CONFLICT,"ASK_NEED")));
            if(Set.of(Intent.OUTSIDE_CATALOG,Intent.EXTERNAL_REQUEST).contains(state.lastIntent()))
                return completed(turn,progress,finish(request,session,state,tools,emptyResponse(state.lastIntent()==Intent.OUTSIDE_CATALOG?ChatContracts.Outcome.NOT_CARRIED:ChatContracts.Outcome.UNSUPPORTED,"NONE")));
            int reads=resumedPage==null?0:1,repairs=0;
            if(understood!=null) {
                var accepted=new LinkedHashMap<String,Object>();accepted.put("accepted",true);
                var acceptedState=json.valueToTree(Map.of("revision",state.revision(),"intent",state.lastIntent(),"need",state.need(),"profiles",state.profiles()));
                if(state.catalogQuery()!=null)((com.fasterxml.jackson.databind.node.ObjectNode)acceptedState).set("catalogQuery",json.valueToTree(state.catalogQuery()));
                accepted.put("state",ChatInputs.compactSnapshot(acceptedState));
                accepted.put("stateSemantics","COMPLETE_SNAPSHOT_OMITTED_FIELDS_UNSET");
                if(understood.searchPlan()!=null&&"NONE".equals(state.pendingQuestion())&&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK).contains(state.lastIntent())) {
                    check(cancelled);status.accept("Mình đang tìm sản phẩm phù hợp…");
                    var page=tools.search(understood.searchPlan());reads=1;progress.searched(understood.searchPlan(),page);
                    log.info("Chat read turnId={} tool=search_products source=understand_plan eligibleProducts={} returned={}",request.turnId(),page.eligibleProducts(),page.products().stream().map(c->c.variant().productId()).toList());
                    accepted.put("data",page);
                    accepted.put("instruction","First search is complete. facts/variants are tables with column headers. Finish now if sufficient; only read again for missing evidence or pagination. Preserve all hard constraints.");
                }
                accepted.put("remainingReadTools",Math.max(0,Math.min(3-reads,turn.remainingGenerations()-1)));
                for(var call:understood.calls())turn.respond(call,accepted);
            }
            for(int round=0;round<4;round++) {
                check(cancelled);
                var allowed=allowedFunctions(state.lastIntent(),tools.overviewRead(),reads,turn.remainingGenerations());
                if(reads==0&&turn.remainingGenerations()>1&&"NONE".equals(state.pendingQuestion())
                        &&Set.of(Intent.SEARCH,Intent.AVAILABILITY_CHECK,Intent.DISCOVER).contains(state.lastIntent()))
                    allowed=List.of("search_products");
                if(!"NONE".equals(Objects.requireNonNullElse(state.pendingQuestion(),"NONE")))allowed=List.of("finish_consultation");
                else if(tools.searched()&&tools.exhaustive()&&tools.ledger().isEmpty())allowed=List.of("finish_consultation");
                else if(reads>0&&tools.searched()&&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK).contains(state.lastIntent())
                        &&state.need().requiredAttributes().isEmpty()&&state.need().askedAttributes().isEmpty()
                        &&state.need().textRequirements().isEmpty()
                        &&state.need().anchors().isEmpty()&&!state.need().outfit())allowed=List.of("finish_consultation");
                if(reads>0)status.accept("Mình đang chuẩn bị lời tư vấn cho bạn…");
                List<ChatModel.Call> calls;
                if(reads>0&&allowed.contains("finish_consultation"))progress.consultationStarted=true;
                try {calls=turn.next(allowed);}
                catch(ChatRejectedToolCalls rejected) {
                    if(rejected.finalResponseFormatFailure()&&progress.checkpoint!=null
                            &&(progress.catalogRead||state.lastIntent()==Intent.ADVICE))throw rejected;
                    if(++repairs>1||turn.remainingGenerations()==0)throw rejected;
                    rejectArguments(turn,rejected,state.revision(),request.turnId());continue;
                }
                long actualReads=calls.stream().filter(c->!c.name().equals("finish_consultation")).count();
                if(actualReads+reads>3||calls.stream().anyMatch(c->c.name().equals("finish_consultation"))&&calls.size()>1) {
                    for(var call:calls)turn.respond(call,Map.of("error","TOOL_BATCH_NOT_ALLOWED","remainingReadTools",3-reads));
                    continue;
                }
                for(var call:calls) {
                    if(call.name().equals("finish_consultation")) {
                        Response response=null;
                        try {
                            response=decode(call,Response.class);
                            if(!tools.searched()&&!tools.detailsRead()&&response.selectedChoices().isEmpty()
                                    &&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK,Intent.OUTFIT).contains(state.lastIntent())
                                    &&response.outcome()!=ChatContracts.Outcome.CONFLICT&&response.outcome()!=ChatContracts.Outcome.NEED_CLARIFICATION) {
                                // A terminal availability claim still needs an authoritative shop read.
                                status.accept("Mình đang tìm sản phẩm phù hợp…");
                                var fallbackSearch=new Search(List.of(),List.of(),null);
                                var page=tools.search(fallbackSearch);reads++;progress.searched(fallbackSearch,page);
                                turn.respond(call,Map.of("error","SHOP_READ_FOUND_CANDIDATES","data",page,
                                        "instruction","These candidates satisfy hard constraints. Evaluate their relevance and finish using their issued IDs and facts, or ask a necessary clarification. Do not claim absence."));
                                continue;
                            }
                            status.accept(response.selectedChoices().isEmpty()?"Mình đang hoàn thiện câu trả lời…":"Mình đang kiểm tra giá và tình trạng hàng…");
                            return completed(turn,progress,finish(request,session,state,tools,response));
                        }
                        catch(AiCatalogTools.StaleEvidenceException changed){return completed(turn,progress,unavailable(request,session,state));}
                        catch(IllegalStateException invalid) {
                            log.info("Chat correction turnId={} reason={}",request.turnId(),invalid.getMessage());
                            if(++repairs>1||round==3) {
                                if(invalid instanceof AiNarrativeGuard.RejectedNarrative&&response!=null)
                                    return completed(turn,progress,finish(request,session,state,tools,withoutNarrative(response)));
                                throw invalid;
                            }
                            turn.respond(call,Map.of("error",Objects.toString(invalid.getMessage(),"INVALID_EVIDENCE"),"availableFacts",tools.ledger().values().stream().flatMap(c->c.facts().stream()).filter(f->f.field()==FactField.PRICE||f.field()==FactField.CATEGORY).toList(),"instruction","Use variant IDs and their own facts issued in THIS turn. CURRENT_TURN_READ_REQUIRED means read search/details first; previous views are references, not fresh evidence. For outfits include anchor AND complementary items; compare their SUM with total bounds. An unsuccessful outfit has EMPTY selectedChoices and no outfitPlan. Both comparison subjects must be selected with their own facts. EXHAUSTED requires an exhaustive read; otherwise return NO_EXACT_MATCH or read another page. SEARCH_REQUIRED means call search_products before concluding. Respect list limits. Correct within remaining budget."));
                        }
                    } else {
                        reads++;
                        try {
                            status.accept(switch(call.name()) {
                                case "browse_catalog_overview" -> "Mình đang xem các nhóm hàng của shop…";
                                case "search_products" -> "Mình đang tìm sản phẩm phù hợp…";
                                case "get_product_details" -> "Mình đang xem kỹ thông tin sản phẩm…";
                                default -> throw invalid();
                            });
                            Object result=switch(call.name()) {
                                case "browse_catalog_overview" -> tools.overview();
                                case "search_products" -> {
                                    var plan=decode(call,Search.class);var page=tools.search(plan);progress.searched(plan,page);yield page;
                                }
                                case "get_product_details" -> tools.details(decode(call,Details.class));
                                default -> throw invalid();
                            };
                            if(call.name().equals("get_product_details")&&!((List<?>)result).isEmpty())progress.productsRead=true;
                            if(result instanceof AiCatalogTools.Page page)log.info("Chat read turnId={} tool={} eligibleProducts={} returned={} order={} scope={}",request.turnId(),call.name(),page.eligibleProducts(),page.products().stream().map(c->c.variant().productId()).toList(),page.order(),page.scope());
                            check(cancelled);turn.respond(call,Map.of("data",result,"remainingReadTools",Math.max(0,Math.min(3-reads,turn.remainingGenerations()-1)),"appliedNeedRevision",state.revision(),
                                    "evidenceGuidance","facts/variants are row tables indexed by factColumns/variantColumns. Cite exact fact IDs. Search already provides verified representative facts: finish directly if sufficient. Read details only for missing information or a different variant. Names/descriptions support tentative styling, not physical properties. Never repeat an identical search; use its cursor only when more candidates are needed."));
                        } catch(IllegalStateException|IllegalArgumentException badRequest) {
                            if(++repairs>1)throw badRequest;
                            turn.respond(call,Map.of("error","INVALID_READ_REQUEST","remainingReadTools",3-reads,
                                    "validProductIds",List.copyOf(tools.ledger().keySet()),"instruction","Use productId for details, variantId for selection. Do not invent IDs or cursor values."));
                        }
                    }
                }
            }
            throw invalid("Tool budget exceeded");
        }
    }
    private static Answer completed(ChatModel.NativeTurn turn,Progress progress,Answer answer) {
        progress.completed=true;turn.completed(true);return answer;
    }
    private AiCatalogTools tools(UUID userId,ChatContracts.Request request,State state) {
        List<UUID> ranking=List.of();
        if(state.lastIntent()==Intent.DISCOVER&&state.need().productType()==ProductType.ANY) {
            try {ranking=Objects.requireNonNullElse(recommendation.discover(userId,request.sessionId()),List.of());}
            catch(RuntimeException unavailable){ranking=List.of();}
        }
        return new AiCatalogTools(catalog,inventory,state,ranking).forTurn(request.turnId());
    }
    private Answer degrade(UUID userId,ChatContracts.Request request,ChatContracts.Session session,Progress progress,
                           Consumer<String> status,BooleanSupplier cancelled,long deadline,RuntimeException failure) {
        check(cancelled);status.accept("Mình đang kiểm tra lại các mẫu đang có…");
        var state=progress.checkpoint;var tools=tools(userId,request,state);var page=tools.search(progress.searchPlan);
        // Outfit plans may need complementary roles beyond the first candidate page.
        for(int i=0;state.need().outfit()&&page.nextCursor()!=null&&i<2;i++) {
            check(cancelled);if(System.nanoTime()>=deadline)throw failure;
            page=tools.search(new Search(progress.searchPlan.keywords(),progress.searchPlan.categorySlugs(),page.nextCursor()));
        }
        check(cancelled);if(System.nanoTime()>=deadline)throw failure;
        if(tools.ledger().isEmpty()) {
            var answer=finish(request,session,state,tools,emptyResponse(tools.emptyOutcome(),"NONE"));
            return new Answer(answer.result(),answer.session(),true);
        }
        try {
            var plan=ChatDegradedPlan.from(tools);var verified=guard.verify(plan,tools);
            check(cancelled);if(System.nanoTime()>=deadline)throw failure;
            var result=verified.products().isEmpty()?renderer.render(request,verified):renderer.renderNeutral(request,verified);
            var answer=persist(request,session,state,verified.plan(),result,tools.lastSearch());
            log.info("Chat degraded result turnId={} reason={} products={}",request.turnId(),ChatFailure.code(failure),verified.products().size());
            return new Answer(answer.result(),answer.session(),true);
        } catch(AiCatalogTools.StaleEvidenceException changed) {
            check(cancelled);var answer=unavailable(request,session,state);return new Answer(answer.result(),answer.session(),true);
        }
    }
    static List<String> allowedFunctions(Intent intent,boolean overviewRead,int reads,int remainingGenerations) {
        if(reads>=3||remainingGenerations<=1||intent==Intent.GREETING||intent==Intent.SIZE_GUIDANCE)return List.of("finish_consultation");
        if(intent==Intent.STORE_OVERVIEW)return List.of(overviewRead?"finish_consultation":"browse_catalog_overview");
        return List.of("browse_catalog_overview","search_products","get_product_details","finish_consultation");
    }
    private Understanding understand(ChatModel.NativeTurn turn,State old,String message,UUID turnId) {
        for(int attempt=0;attempt<2;attempt++) {
            List<ChatModel.Call> calls;
            try {calls=turn.next(List.of("understand_turn"));}
            catch(ChatRejectedToolCalls rejected) {
                if(attempt>0||turn.remainingGenerations()==0)throw rejected;
                rejectArguments(turn,rejected,old.revision(),turnId);continue;
            }
            if(calls.size()!=1&&!identicalNeedCalls(calls,old,message)) {
                log.info("Chat understand repair turnId={} revision={} reason=EXACTLY_ONE_NEED_PATCH_REQUIRED",turnId,old.revision());
                for(var call:calls)turn.respond(call,Map.of("error","EXACTLY_ONE_NEED_PATCH_REQUIRED","instruction","Submit one understand_turn call containing all changes. None of this batch was applied."));
                if(attempt>0)throw invalid("EXACTLY_ONE_NEED_PATCH_REQUIRED");
                continue;
            }
            var call=calls.getFirst();
            try {
                var patch=decode(call,Patch.class);validateModelPatch(patch);validateCatalogScope(patch,catalog.facets());
                var state=reducer.apply(old,patch,message);
                if(patch.operation()==Operation.EXPAND_MORE)state=moreState(state);
                validateAvailabilityTarget(state,patch);
                return new Understanding(state,calls,patch.searchPlan());
            } catch(AiNeedReducer.ReferenceException reference){throw reference;}
            catch(IllegalStateException|IllegalArgumentException invalid) {
                String reason=Objects.toString(invalid.getMessage(),"");
                log.info("Chat understand repair turnId={} revision={} reason={}",turnId,old.revision(),reason.matches("[A-Z][A-Z0-9_]{0,100}")?reason:"INVALID_NEED_PATCH");
                if(attempt>0)throw invalid;
                for(var duplicate:calls)turn.respond(duplicate,Map.of("error","INVALID_NEED_PATCH","reason",Objects.toString(invalid.getMessage(),"INVALID_PATCH"),"expectedRevision",old.revision(),"instruction",needRepair(reason)));
            }
        }
        throw invalid();
    }
    private static String needRepair(String reason) {
        if(reason.startsWith("CATALOG_SCOPE_"))return "Decide scope from catalogFacets. For in-shop shopping provide searchPlan.categorySlugs with relevant existing slugs as scope evidence, not filters. Unrelated industries require intent OUTSIDE_CATALOG and no search. For genuine ambiguity ask one focused clarification. Never label missing stock outside the industry.";
        if(reason.contains("CATALOGQUERY_REQUIREDGROUPS"))return "Fix catalogQuery.requiredGroups: broad browsing is []; a concrete garment is [[\"phrase\",\"synonym\"]]. Never include an empty inner group [[]]. Preserve every mandatory feature; do not delete a required criterion merely to pass validation.";
        if(reason.contains("TEXT_REQUIREMENT"))return "Correct only the rejected requirement. Omit key for new criteria: server owns internal keys. Each criterion needs strength and exact current source. PREFERRED style/occasion may omit phrases; REQUIRED needs nonblank anyOf or noneOf phrases, max 8 each and 120 characters each. Do not downgrade a mandatory request to make validation pass.";
        return "Return valid typed updates with sourceId or quotedText copied exactly from the CURRENT message. RESTORE needs the intended reference.viewId. Do not copy old constraints, invent quotes or infer size.";
    }
    private boolean identicalNeedCalls(List<ChatModel.Call> calls,State old,String message) {
        if(calls.isEmpty()||calls.size()>8||calls.stream().anyMatch(c->!c.name().equals("understand_turn")))return false;
        try {
            var patches=calls.stream().map(c->decode(c,Patch.class)).toList();
            if(patches.stream().distinct().count()==1)return true;
            // Equivalent quotes/offsets may differ, but every proposal must validate independently.
            State first=null;
            for(var patch:patches) {
                validateModelPatch(patch);var candidate=reducer.apply(old,patch,message);validateAvailabilityTarget(candidate,patch);
                if(first==null)first=candidate;
                else if(!first.need().equals(candidate.need())||!Objects.equals(first.catalogQuery(),candidate.catalogQuery())||!first.profiles().equals(candidate.profiles())||first.lastIntent()!=candidate.lastIntent()||!Objects.equals(first.pendingQuestion(),candidate.pendingQuestion())||patch.operation()!=patches.getFirst().operation())return false;
            }
            return true;
        }
        catch(IllegalStateException|IllegalArgumentException invalid){return false;}
    }
    private static void rejectArguments(ChatModel.NativeTurn turn,ChatRejectedToolCalls rejected,long revision,UUID turnId) {
        String reason=ChatFailure.diagnostic(rejected);
        log.info("Chat argument repair turnId={} revision={} reason={}",turnId,revision,reason);
        for(var call:rejected.calls()) {
            @SuppressWarnings("unchecked") var fields=(Map<String,Object>)AiSchemas.schema(AiSchemas.TOOLS.get(call.name())).get("properties");
            String guidance=call.name().equals("understand_turn")?ChatCanonicalValues.description()+" Sources use only sourceId OR quotedText, never backend offsets.":
                    call.name().equals("search_products")?"Only keywords/categorySlugs/cursor; hard filters are already server-owned. Omit cursor for a first page; never stringify null.":"Use this function's exact schema and current issued evidence.";
            if(reason.contains("TEXT_REQUIREMENT"))guidance=needRepair(reason);
            if(reason.startsWith("ARGUMENTS_ARRAY_TOO_SHORT_"))guidance=reason.contains("CATALOGQUERY_REQUIREDGROUPS")?needRepair(reason):"The named array in "+reason+" is too short. Supply the required items for that field only; keep the accepted need unchanged.";
            if(reason.startsWith("ARGUMENTS_ARRAY_LIMIT_"))guidance+=" Reduce the named array to the reported MAX. Optional suggestedActions/comparisonPoints/usageAssessments/referenceQuotes may be empty. Do not add facts or change the accepted need to repair formatting.";
            turn.respond(call,Map.of("error","INVALID_TOOL_ARGUMENTS","reason",reason,"expectedRevision",revision,"allowedFields",fields.keySet(),
                    "instruction","Correct the same tool "+call.name()+"; no rejected call was executed. "+guidance+" Omit optional null fields."));
        }
    }
    private static State moreState(State s) {
        return new State(s.schemaVersion(),s.revision(),s.need(),s.profiles(),s.views(),s.provenance(),s.shown(),s.pendingQuestion(),s.lastIntent(),s.lastResponse(),true,s.catalogQuery());
    }
    private JsonNode modelState(State state) {
        var input=json.<com.fasterxml.jackson.databind.node.ObjectNode>valueToTree(state);
        // Replay, audit sources and shown-item exclusion are server-owned; need/profiles/views retain the meaning.
        input.remove(List.of("lastResponse","provenance","shown"));
        return ChatInputs.compactSnapshot(input);
    }
    static void validateCatalogScope(Patch patch,ChatCatalogReader.Facets facets) {
        if(patch.catalogQuery()!=null&&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK).contains(patch.intent())&&"ASK_NEED".equals(patch.questionCode()))
            throw invalid("CATALOG_SCOPE_KNOWN_QUERY_MUST_NOT_ASK_GARMENT_TYPE_AGAIN");
        if(patch.catalogQuery()==null||!Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK).contains(patch.intent())
                ||!"NONE".equals(patch.questionCode()))return;
        var categories=facets.categories().stream().map(ChatCatalogReader.CategoryOption::slug).collect(java.util.stream.Collectors.toSet());
        if(patch.searchPlan()==null||patch.searchPlan().categorySlugs().isEmpty()
                ||!categories.containsAll(patch.searchPlan().categorySlugs()))throw invalid("CATALOG_SCOPE_REQUIRES_RELEVANT_REAL_CATEGORY_EVIDENCE");
    }
    static void validateAvailabilityTarget(State state,Patch patch) {
        var need=state.need();
        if(state.lastIntent()==Intent.AVAILABILITY_CHECK&&state.catalogQuery()==null&&need.productType()==ProductType.ANY&&need.brand()==null&&need.anchors().isEmpty()
                &&(patch.questionCode()==null||patch.questionCode().equals("NONE")))
            throw invalid("AVAILABILITY_REQUIRES_PRODUCT_TYPE_BRAND_REFERENCE_OR_CLARIFICATION");
    }
    static void validateModelPatch(Patch patch) {
        if(patch==null||patch.intent()==null||patch.operation()==null)throw invalid("PATCH_REQUIRES_INTENT_AND_OPERATION");
        if(patch.operation()==Operation.EXPAND_MORE&&(!patch.updates().isEmpty()||!patch.negativeConstraints().isEmpty()||patch.reference()!=null
                ||!patch.outfitPieces().isEmpty()||!patch.textRequirements().isEmpty()||patch.recipient()!=null||patch.catalogQuery()!=null))
            throw invalid("EXPAND_MORE_MUST_KEEP_ACCEPTED_NEED_USE_REFINE_FOR_CHANGES");
        if(patch.searchPlan()!=null&&patch.searchPlan().cursor()!=null)throw invalid("INITIAL_SEARCH_PLAN_CANNOT_HAVE_CURSOR");
        if(patch.operation()==Operation.REFINE&&Set.of(Intent.SEARCH,Intent.OUTFIT).contains(patch.intent())
                &&patch.updates().isEmpty()&&patch.negativeConstraints().isEmpty()&&patch.reference()==null
                &&patch.outfitPieces().isEmpty()&&patch.textRequirements().isEmpty()&&patch.recipient()==null&&patch.catalogQuery()==null
                &&(patch.questionCode()==null||patch.questionCode().equals("NONE")))
            throw invalid("EMPTY_REFINEMENT_REQUIRES_DELTA_REFERENCE_OR_CLARIFICATION");
    }
    private ChatService.Answer finish(ChatContracts.Request request,ChatContracts.Session session,State state,AiCatalogTools tools,Response response) {
        if(!shoppingTargetKnown(state)&&!response.selectedChoices().isEmpty())response=emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,"ASK_NEED");
        if(state.lastIntent()==Intent.ADVICE&&state.need().anchors().isEmpty()&&!response.selectedChoices().isEmpty())
            response=emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,state.need().askedAttributes().isEmpty()?"ASK_REFERENCE":"NONE");
        var verified=guard.verify(response,tools);
        log.info("Chat result turnId={} outcome={} products={} groundedNarrative={} searched={} exhaustive={}",request.turnId(),verified.plan().outcome(),verified.products().stream().map(ChatCatalogReader.Variant::productId).toList(),verified.plan().narrative()!=null,tools.searched(),tools.exhaustive());
        var result=renderer.render(request,verified);
        return persist(request,session,state,verified.plan(),result,tools.lastSearch());
    }
    private static boolean shoppingTargetKnown(State state) {
        var n=state.need();
        return !Set.of(Intent.SEARCH,Intent.AVAILABILITY_CHECK).contains(state.lastIntent())||state.catalogQuery()!=null||n.productType()!=ProductType.ANY
                ||n.brand()!=null||!n.anchors().isEmpty()||n.outfit();
    }
    private ChatService.Answer persist(ChatContracts.Request request,ChatContracts.Session session,State state,Response response,ChatContracts.Result result) {
        return persist(request,session,state,response,result,null);
    }
    private ChatService.Answer persist(ChatContracts.Request request,ChatContracts.Session session,State state,Response response,ChatContracts.Result result,Search searchPlan) {
        var views=new ArrayList<>(state.views());
        if(!result.products().isEmpty())views.add(new View(request.turnId().toString(),state.need(),result.products().stream().map(ChatCatalogReader.Variant::productId).toList(),result.products().stream().map(p->new DisplayedVariant(p.productId(),p.variantId())).toList(),result.products().stream().map(p->new ProductReference(p.productId(),p.name(),p.categoryName())).toList(),searchPlan,state.catalogQuery()));
        var shown=new LinkedHashSet<>(state.shown());result.products().forEach(p->shown.add(p.productId()));
        var next=new State(state.schemaVersion(),state.revision(),state.need(),state.profiles(),views.stream().skip(Math.max(0,views.size()-6)).toList(),state.provenance(),List.copyOf(shown),response.nextQuestionCode(),state.lastIntent(),response,false,state.catalogQuery());
        var projected=new ChatContracts.Session(session.messages(),result.suggestedActions(),next);
        return new ChatService.Answer(result,projected);
    }
    private ChatService.Answer unavailable(ChatContracts.Request request,ChatContracts.Session session,State state) {
        var response=emptyResponse(ChatContracts.Outcome.VARIANT_UNAVAILABLE,"NONE");
        return persist(request,session,state,response,renderer.catalogChanged(request));
    }
    public ChatContracts.Result replay(ChatContracts.Request request,RedisChatSessionStore.StoredTurn stored) {
        if(!"DONE".equals(stored.state())||stored.result()==null)throw RedisChatSessionStore.error(HttpStatus.CONFLICT,"CHAT_CANCELLED");
        if(stored.aiState()==null)throw RedisChatSessionStore.error(HttpStatus.CONFLICT,"CHAT_SESSION_UPGRADE_REQUIRED");
        if(stored.result().products().isEmpty())return stored.result();
        var state=stored.aiState();var tools=new AiCatalogTools(catalog,inventory,state,List.of());
        if(state.need().sort()!=Sort.RELEVANCE)tools.search(new Search(List.of(),List.of(),null));
        tools.details(new Details(stored.result().products().stream().map(ChatCatalogReader.Variant::productId).toList()));
        try {
            var previous=state.lastResponse();if(previous==null)throw invalid();
            var choices=previous.selectedChoices().stream().map(c->new Choice(c.variantId(),c.reasonCodes(),tools.facts(tools.issued().get(c.variantId())).stream().filter(f->f.field()==FactField.PRICE||f.field()==FactField.CATEGORY).map(Fact::id).toList())).toList();
            var comparisons=previous.comparisonPoints().stream().map(p->new Comparison(p.leftVariantId(),p.rightVariantId(),p.operator(),comparisonFacts(p,tools))).toList();
            var refreshed=new Response(choices,comparisons,previous.outfitPlan(),List.of(),previous.unknowns(),ChatContracts.Outcome.FOUND,"NONE",previous.suggestedActions(),previous.contentOrder(),previous.narrative());
            // Replay reuses a completed search decision, never another provider request.
            tools.markReplayedSearch();var verified=guard.verify(refreshed,tools);
            return renderer.isNeutral(stored.result())?renderer.renderNeutral(request,verified):renderer.render(request,verified);
        } catch(RuntimeException changed) {return unavailable(request,ChatContracts.Session.empty(),state).result();}
    }
    private List<String> comparisonFacts(Comparison point,AiCatalogTools tools) {
        var field=switch(point.operator()){case PRICE->FactField.PRICE;case SIZES->FactField.SIZE;case COLORS->FactField.COLOR;case MATERIAL->FactField.MATERIAL;};
        return List.of(point.leftVariantId(),point.rightVariantId()).stream().flatMap(id->tools.facts(tools.issued().get(id)).stream()).filter(f->f.field()==field).map(Fact::id).toList();
    }
    private Patch command(ChatContracts.Request request,ChatContracts.Session session,State state) {
        if(request.actionId()==null)return null;
        if(request.actionId().equals("SIZE_GUIDE")) {
            if(!request.message().equals("Hướng dẫn chọn size"))throw invalid("STARTER_ACTION_LABEL_MISMATCH");
            return new Patch(state.revision(),Intent.SIZE_GUIDANCE,Operation.REFINE,null,List.of(),List.of(),null,List.of(),"ASK_NEED");
        }
        var action=session.actions().stream().filter(a->a.id().equals(request.actionId())&&a.label().equals(request.message())).findFirst().orElseThrow(AiChatTypes::invalid);
        var source=new Source(request.message(),0,request.message().length());
        var updates=new ArrayList<Update>();Intent intent=Intent.SEARCH;Operation op=Operation.REFINE;String question="NONE";Reference reference=null;
        switch(action.id()) {
            case "GENDER_MALE","GENDER_FEMALE","GENDER_ALL" -> updates.add(new Update(Field.GENDER,PatchOp.SET,action.id().substring("GENDER_".length()),source));
            case "EXPAND_MORE" -> {op=Operation.EXPAND_MORE;if(state.need().outfit())intent=Intent.OUTFIT;}
            case "COMPARE" -> {intent=Intent.COMPARE;if(state.views().isEmpty()||state.views().getLast().products().size()<2)throw invalid();reference=new Reference(state.views().getLast().id(),null,null,null,List.of(1,2));}
            case "ASK_NEED" -> {op=Operation.NEW_SEARCH;question="ASK_NEED";}
            case "ASK_SIZE","ASK_COLOR","ASK_BUDGET","ASK_GENDER" -> question=action.id();
            default -> throw invalid();
        }
        return new Patch(state.revision(),intent,op,null,updates,List.of(),reference,List.of(),question);
    }
    static boolean conflict(Need n) {return conflict(n.minPrice(),n.maxPrice())||conflict(n.outfitMinPrice(),n.outfitMaxPrice())||n.color()!=null&&n.negatives().stream().filter(x->x.field()==Field.COLOR).anyMatch(x->x.values().stream().anyMatch(c->AiCatalogTools.norm(c).equals(AiCatalogTools.norm(n.color()))));}
    private static boolean conflict(Bound min,Bound max){return min!=null&&max!=null&&(min.amount().compareTo(max.amount())>0||min.amount().compareTo(max.amount())==0&&(!min.inclusive()||!max.inclusive()));}
    static Response emptyResponse(ChatContracts.Outcome outcome,String question){return new Response(List.of(),List.of(),null,List.of(),List.of(),outcome,question,List.of(),List.of());}
    private static Response withoutNarrative(Response p){return new Response(p.selectedChoices(),p.comparisonPoints(),p.outfitPlan(),p.usageAssessments(),p.unknowns(),p.outcome(),p.nextQuestionCode(),p.suggestedActions(),p.contentOrder());}
    private <T>T decode(ChatModel.Call call,Class<T> type){
        try{return json.treeToValue(call.arguments(),type);}
        catch(Exception bad){
            for(Throwable cause=bad;cause!=null;cause=cause.getCause())if(cause instanceof InvalidResponseException invalid)throw invalid;
            throw invalid("INVALID_STRUCTURED_ARGUMENTS");
        }
    }
    private static void check(BooleanSupplier cancelled){if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();}
}
