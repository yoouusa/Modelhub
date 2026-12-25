package cn.modelhub.evaluation;

import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class MockModels {
    record Output(String d, String q) {}

    // Match by ID so filtering or reordering reviews cannot shift the predictions.
    private static final Map<String, Output> OUTPUTS = Map.of(
            "01", new Output("pos", "pos"),
            "02", new Output("neu", "pos"),
            "03", new Output("neg", "neg"),
            "04", new Output("neg", "neu"),
            "05", new Output("neu", "neu"),
            "06", new Output("pos", "timeout"));

    Output predict(String id) {
        var output = OUTPUTS.get(id);
        if (output == null) throw new IllegalArgumentException("No mock prediction for review " + id);
        return output;
    }
}
