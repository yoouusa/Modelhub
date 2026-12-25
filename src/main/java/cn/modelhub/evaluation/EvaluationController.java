package cn.modelhub.evaluation;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class EvaluationController {
    private final EvaluationService service;

    EvaluationController(EvaluationService service) {
        this.service = service;
    }

    @GetMapping("/predictions")
    List<EvaluationService.Prediction> predictions() {
        return service.report().rows();
    }

    @GetMapping("/report")
    EvaluationService.Report report() {
        return service.report();
    }
}
