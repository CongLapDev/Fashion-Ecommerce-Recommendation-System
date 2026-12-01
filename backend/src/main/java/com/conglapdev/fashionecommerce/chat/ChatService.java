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
    public record Answer(ChatContracts.Result result, ChatContracts.Session session) {}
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
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(50);
        Patch command=command(request,session,old);
        if(command!=null&&!"NONE".equals(command.questionCode())) {
            var state=reducer.apply(old,command,request.message());
            return finish(request,session,state,new AiCatalogTools(catalog,inventory,state,List.of()),emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,command.questionCode()));
        }
        State prepared=command==null?old:reducer.apply(old,command,request.message());
        if(command!=null&&command.operation()==Operation.EXPAND_MORE)prepared=moreState(prepared);
        try(var turn=model.open(Map.of("state",modelState(prepared),"understoodByServer",command!=null,"message",request.message(),"conversation",session.messages(),"supportedTypes",catalog.typeOptions(),"presentationMode","GROUNDED_NATURAL_LANGUAGE"),cancelled,deadline)) {
            State state;
            if(command!=null)state=prepared;
            else {
                try {state=understand(turn,old,request.message());}
                catch(AiNeedReducer.ReferenceException ambiguity) {
                    return finish(request,session,old,new AiCatalogTools(catalog,inventory,old,List.of()),emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,"ASK_REFERENCE"));
                }
            }
            var ranking=List.<UUID>of();
            if(state.lastIntent()==Intent.DISCOVER&&state.need().productType()==ProductType.ANY) {
                status.accept("Mình đang tìm gợi ý cho bạn…");
                try {ranking=Objects.requireNonNullElse(recommendation.discover(userId,request.sessionId()),List.of());}
                catch(RuntimeException unavailable){ranking=List.of();}
            }
            var tools=new AiCatalogTools(catalog,inventory,state,ranking);
            log.info("Chat need turnId={} revision={} intent={} type={} audience={} sort={} scope={} requirementKeys={}",request.turnId(),state.revision(),state.lastIntent(),state.need().productType(),state.need().gender(),state.need().sort(),state.need().resultScope(),state.need().textRequirements().stream().map(TextRequirement::key).toList());
            if(conflict(state.need()))return finish(request,session,state,tools,emptyResponse(ChatContracts.Outcome.CONFLICT,"ASK_NEED"));
            if(Set.of(Intent.OUTSIDE_CATALOG,Intent.EXTERNAL_REQUEST).contains(state.lastIntent()))
                return finish(request,session,state,tools,emptyResponse(state.lastIntent()==Intent.OUTSIDE_CATALOG?ChatContracts.Outcome.NOT_CARRIED:state.lastIntent()==Intent.EXTERNAL_REQUEST?ChatContracts.Outcome.UNSUPPORTED:ChatContracts.Outcome.NEED_CLARIFICATION,"NONE"));
            int reads=0,repairs=0;
            for(int round=0;round<4;round++) {
                check(cancelled);
                var allowed=reads>=3||turn.remainingGenerations()<=1?List.of("finish_consultation"):List.of("browse_catalog_overview","search_products","get_product_details","finish_consultation");
                if(reads>0)status.accept("Mình đang chuẩn bị lời tư vấn cho bạn…");
                var calls=turn.next(allowed);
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
                                var page=tools.search(new Search(List.of(),List.of(),null));reads++;
                                if(page.products().isEmpty())return finish(request,session,state,tools,emptyResponse(tools.emptyOutcome(),"NONE"));
                                turn.respond(call,Map.of("error","SHOP_READ_FOUND_CANDIDATES","data",page,
                                        "instruction","These candidates satisfy hard constraints. Evaluate their relevance and finish using their issued IDs and facts, or ask a necessary clarification. Do not claim absence."));
                                continue;
                            }
                            status.accept(response.selectedChoices().isEmpty()?"Mình đang hoàn thiện câu trả lời…":"Mình đang kiểm tra giá và tình trạng hàng…");
                            return finish(request,session,state,tools,response);
                        }
                        catch(AiCatalogTools.StaleEvidenceException changed){return unavailable(request,session,state);}
                        catch(IllegalStateException invalid) {
                            log.info("Chat correction turnId={} reason={}",request.turnId(),invalid.getMessage());
                            if(++repairs>1||round==3) {
                                if(invalid instanceof AiNarrativeGuard.RejectedNarrative&&response!=null)
                                    return finish(request,session,state,tools,withoutNarrative(response));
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
                                case "search_products" -> tools.search(decode(call,Search.class));
                                case "get_product_details" -> tools.details(decode(call,Details.class));
                                default -> throw invalid();
                            };
                            if(result instanceof AiCatalogTools.Page page)log.info("Chat read turnId={} tool={} eligibleProducts={} returned={} order={} scope={}",request.turnId(),call.name(),page.eligibleProducts(),page.products().stream().map(c->c.variant().productId()).toList(),page.order(),page.scope());
                            check(cancelled);turn.respond(call,Map.of("data",result,"remainingReadTools",Math.max(0,Math.min(3-reads,turn.remainingGenerations()-1)),"appliedNeedRevision",state.revision(),
                                    "evidenceGuidance","Product names/reference descriptions MAY support tentative occasion/style suitability. They do NOT verify physical attributes or fit. Review additionalCandidates and read details of promising product IDs before concluding absence. Known taxonomy is already in the input; prefer details over another overview."));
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
    private State understand(ChatModel.NativeTurn turn,State old,String message) {
        for(int attempt=0;attempt<2;attempt++) {
            var calls=turn.next(List.of("understand_turn"));
            if(calls.size()!=1) {
                for(var call:calls)turn.respond(call,Map.of("error","EXACTLY_ONE_NEED_PATCH_REQUIRED","instruction","Submit one understand_turn call containing all changes. None of this batch was applied."));
                if(attempt>0)throw invalid("EXACTLY_ONE_NEED_PATCH_REQUIRED");
                continue;
            }
            var call=calls.getFirst();
            try {
                var patch=decode(call,Patch.class);validateModelPatch(patch);
                var state=reducer.apply(old,patch,message);
                if(patch.operation()==Operation.EXPAND_MORE)state=moreState(state);
                validateAvailabilityTarget(state,patch);
                turn.respond(call,Map.of("accepted",true,"state",state,"remainingReadTools",Math.max(0,Math.min(3,turn.remainingGenerations()-1))));return state;
            } catch(AiNeedReducer.ReferenceException reference){throw reference;}
            catch(IllegalStateException|IllegalArgumentException invalid) {
                if(attempt>0)throw invalid;
                turn.respond(call,Map.of("error","INVALID_NEED_PATCH","reason",Objects.toString(invalid.getMessage(),"INVALID_PATCH"),"expectedRevision",old.revision(),"instruction","Return only valid typed updates with source.quotedText copied exactly from the CURRENT message. RESTORE requires reference.viewId of the intended earlier view. Do not copy old constraints, invent quotes or infer size."));
            }
        }
        throw invalid();
    }
    private static State moreState(State s) {
        return new State(s.schemaVersion(),s.revision(),s.need(),s.profiles(),s.views(),s.provenance(),s.shown(),s.pendingQuestion(),s.lastIntent(),s.lastResponse(),true);
    }
    private JsonNode modelState(State state) {
        var input=json.<com.fasterxml.jackson.databind.node.ObjectNode>valueToTree(state);
        input.remove("lastResponse"); // A replay receipt is not fresh evidence for the next turn.
        return input;
    }
    static void validateAvailabilityTarget(State state,Patch patch) {
        var need=state.need();
        if(state.lastIntent()==Intent.AVAILABILITY_CHECK&&need.productType()==ProductType.ANY&&need.brand()==null&&need.anchors().isEmpty()
                &&(patch.questionCode()==null||patch.questionCode().equals("NONE")))
            throw invalid("AVAILABILITY_REQUIRES_PRODUCT_TYPE_BRAND_REFERENCE_OR_CLARIFICATION");
    }
    static void validateModelPatch(Patch patch) {
        if(patch==null||patch.intent()==null||patch.operation()==null)throw invalid("PATCH_REQUIRES_INTENT_AND_OPERATION");
        if(patch.operation()==Operation.REFINE&&Set.of(Intent.SEARCH,Intent.OUTFIT).contains(patch.intent())
                &&patch.updates().isEmpty()&&patch.negativeConstraints().isEmpty()&&patch.reference()==null
                &&patch.outfitPieces().isEmpty()&&patch.textRequirements().isEmpty()&&patch.recipient()==null
                &&(patch.questionCode()==null||patch.questionCode().equals("NONE")))
            throw invalid("EMPTY_REFINEMENT_REQUIRES_DELTA_REFERENCE_OR_CLARIFICATION");
    }
    private ChatService.Answer finish(ChatContracts.Request request,ChatContracts.Session session,State state,AiCatalogTools tools,Response response) {
        var verified=guard.verify(response,tools);
        log.info("Chat result turnId={} outcome={} products={} groundedNarrative={} searched={} exhaustive={}",request.turnId(),verified.plan().outcome(),verified.products().stream().map(ChatCatalogReader.Variant::productId).toList(),verified.plan().narrative()!=null,tools.searched(),tools.exhaustive());
        var result=renderer.render(request,verified);
        return persist(request,session,state,verified.plan(),result);
    }
    private ChatService.Answer persist(ChatContracts.Request request,ChatContracts.Session session,State state,Response response,ChatContracts.Result result) {
        var views=new ArrayList<>(state.views());
        if(!result.products().isEmpty())views.add(new View(request.turnId().toString(),state.need(),result.products().stream().map(ChatCatalogReader.Variant::productId).toList(),result.products().stream().map(p->new DisplayedVariant(p.productId(),p.variantId())).toList(),result.products().stream().map(p->new ProductReference(p.productId(),p.name(),p.categoryName())).toList()));
        var shown=new LinkedHashSet<>(state.shown());result.products().forEach(p->shown.add(p.productId()));
        var next=new State(5,state.revision(),state.need(),state.profiles(),views.stream().skip(Math.max(0,views.size()-6)).toList(),state.provenance(),List.copyOf(shown),response.nextQuestionCode(),state.lastIntent(),response);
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
            tools.markReplayedSearch();return renderer.render(request,guard.verify(refreshed,tools));
        } catch(RuntimeException changed) {return unavailable(request,ChatContracts.Session.empty(),state).result();}
    }
    private List<String> comparisonFacts(Comparison point,AiCatalogTools tools) {
        var field=switch(point.operator()){case PRICE->FactField.PRICE;case SIZES->FactField.SIZE;case COLORS->FactField.COLOR;case MATERIAL->FactField.MATERIAL;};
        return List.of(point.leftVariantId(),point.rightVariantId()).stream().flatMap(id->tools.facts(tools.issued().get(id)).stream()).filter(f->f.field()==field).map(Fact::id).toList();
    }
    private Patch command(ChatContracts.Request request,ChatContracts.Session session,State state) {
        if(request.actionId()==null)return null;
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
