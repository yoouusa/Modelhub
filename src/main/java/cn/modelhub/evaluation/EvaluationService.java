package cn.modelhub.evaluation;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
class EvaluationService {
    record Prediction(String id, String text, String label, String d, String q) {}
    record Score(int correct, int total) {}
    record Comparison(Score d, Score q) {}
    record Report(Comparison paired, Comparison valid, List<Prediction> rows) {}

    private final Report report;

    // The demo fixtures are immutable. Share a single snapshot between both endpoints.
    EvaluationService(ReviewRepository reviews, MockModels models) {
        var rows = reviews.findAll().stream().map(review -> {
            var output = models.predict(review.id());
            return new Prediction(review.id(), review.text(), review.label(), output.d(), output.q());
        }).toList();
        report = new Report(score(rows, true), score(rows, false), rows);
    }

    Report report() {
        return report;
    }

    static Comparison score(List<Prediction> rows, boolean pairedOnly) {
        int totalD = 0, totalQ = 0, correctD = 0, correctQ = 0;
        for (var row : rows) {
            boolean validD = !"timeout".equals(row.d());
            boolean validQ = !"timeout".equals(row.q());
            if (pairedOnly && !(validD && validQ)) continue;
            if (validD) {
                totalD++;
                if (row.label().equals(row.d())) correctD++;
            }
            if (validQ) {
                totalQ++;
                if (row.label().equals(row.q())) correctQ++;
            }
        }
        return new Comparison(new Score(correctD, totalD), new Score(correctQ, totalQ));
    }
}
