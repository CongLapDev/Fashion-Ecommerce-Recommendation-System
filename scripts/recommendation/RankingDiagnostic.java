import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.recommendation.service.OnlineRanking;
import com.conglapdev.fashionecommerce.recommendation.service.SessionEventStore.SessionEvent;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/** Read-only diagnostic invoking compiled production ranking, not an alternative scoring engine. */
class RankingDiagnostic {
    public static void main(String[] args) {
        var input=new Scanner(System.in);
        Instant time=Instant.parse(input.nextLine());
        int count=Integer.parseInt(input.nextLine());
        var candidates=new ArrayList<CandidateRecord>();
        for(int n=0;n<count;n++) {
            var p=input.nextLine().split("\t");
            candidates.add(new CandidateRecord(UUID.fromString(p[0]),new BigDecimal(p[1]),UUID.fromString(p[2]),
                    UUID.fromString(p[3]),new BigDecimal(p[4]),Instant.parse(p[5]),2,new BigDecimal(p[6])));
        }
        int events=Integer.parseInt(input.nextLine());
        var recent=new ArrayList<SessionEvent>();
        for(int n=0;n<events;n++) {
            var p=input.nextLine().split("\t");
            recent.add(new SessionEvent(UUID.fromString(p[0]),UUID.fromString(p[1]),UUID.fromString(p[2]),
                    new BigDecimal(p[3]),UserEventType.valueOf(p[4]),Instant.parse(p[5])));
        }
        var scored=candidates.stream().map(c->OnlineRanking.score(c,recent,time)).toList();
        var selected=new ArrayList<OnlineRanking.ScoredCandidate>();
        for(var item:OnlineRanking.diversify(scored,150)) {
            System.out.println(item.record().productId()+"\t"+(selected.size()+1)+"\t"+item.finalScore()
                    +"\t"+OnlineRanking.adjusted(item,selected));
            selected.add(item);
        }
    }
}
