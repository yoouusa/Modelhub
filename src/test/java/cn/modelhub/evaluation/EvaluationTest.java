package cn.modelhub.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cn.modelhub.evaluation.EvaluationService.Comparison;
import cn.modelhub.evaluation.EvaluationService.Prediction;
import cn.modelhub.evaluation.EvaluationService.Score;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EvaluationTest {
    @Test
    void sixExamplesKeepTheirOriginalScores() throws IOException {
        var report = new EvaluationService(new ReviewRepository(""), new MockModels()).report();
        assertEquals(List.of("01", "02", "03", "04", "05", "06"),
                report.rows().stream().map(Prediction::id).toList());
        assertEquals("timeout", report.rows().getLast().q());
        assertEquals(new Comparison(new Score(4, 5), new Score(4, 5)), report.paired());
        assertEquals(new Comparison(new Score(4, 6), new Score(4, 5)), report.valid());
    }

    @Test
    void timeoutsOnEitherSideCanLeaveNoPairs() {
        var rows = List.of(new Prediction("01", "A", "pos", "timeout", "pos"),
                new Prediction("02", "B", "neu", "neg", "timeout"),
                new Prediction("03", "C", "neg", "timeout", "timeout"));
        assertEquals(new Comparison(new Score(0, 0), new Score(0, 0)), EvaluationService.score(rows, true));
        assertEquals(new Comparison(new Score(0, 1), new Score(1, 1)), EvaluationService.score(rows, false));
    }

    @Test
    void acceptsBomQuotedCommasAndMultilineText() throws IOException {
        var rows = ReviewRepository.parse("\uFEFFid,text,label\r\n01,\"一,二\r\n三\",pos\r\n");
        assertEquals(List.of(new ReviewRepository.Review("01", "一,二\r\n三", "pos")), rows);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "id,text,label\n", "text,id,label\nA,01,pos",
            "id,text,label\n01,A,pos\n01,B,neg", "id,text,label\n01, ,pos",
            "id,text,label\n01,A,positive", "id,text,label\n01,A,B,pos"})
    void rejectsInvalidReviews(String csv) {
        assertThrows(IllegalArgumentException.class, () -> ReviewRepository.parse(csv));
    }

    @Test
    void noFallbackForUnknownId() {
        assertThrows(IllegalArgumentException.class, () -> new MockModels().predict("99"));
    }
}
