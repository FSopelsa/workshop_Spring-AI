package se.lexicon.resumeevaluator;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class EvaluationController {

    private final EvaluationService service;
    private final PdfEvaluationService pdfService;

    public EvaluationController(EvaluationService service, PdfEvaluationService pdfService) {
        this.service = service;
        this.pdfService = pdfService;
    }

    @PostMapping("/api/evaluate")
    public Evaluation evaluate(@Valid @RequestBody EvaluationRequest request) {
        return service.evaluate(request.resume(), request.jobDescription());
    }

    @PostMapping(path = "/api/evaluate/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Evaluation evaluatePdf(@RequestParam("resume") MultipartFile resume,
                                  @RequestParam("jobDescription") String jobDescription) {
        return pdfService.evaluate(resume, jobDescription);
    }
}
