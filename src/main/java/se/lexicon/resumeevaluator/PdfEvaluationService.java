package se.lexicon.resumeevaluator;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.regex.Pattern;

@Service
public class PdfEvaluationService {

    private static final String REDACTED = "[REDACTED]";
    private static final Pattern EMAIL = Pattern.compile(
            "[\\p{L}\\p{N}._%+'-]+@[\\p{L}\\p{N}.-]+\\.[\\p{L}]{2,}");
    private static final Pattern PHONE = Pattern.compile(
            "(?<![\\p{L}\\d+])(?:"
                    + "(?:\\+1[ .-]?)?(?:\\([2-9]\\d{2}\\)[ .-]?|[2-9]\\d{2}[ .-]?)[2-9]\\d{2}[ .-]?\\d{4}"
                    + "|(?:\\+46[ -]?(?:\\(0\\)[ -]?)?|0)\\d{1,3}[ -]?\\d{3}[ -]?\\d{2}[ -]?\\d{2}"
                    + ")(?![\\p{L}\\d]|[.-]\\d)");
    private static final Pattern ADDRESS = Pattern.compile(
            "^\\h*(?:(?:street\\h+address|address|adress)\\h*:\\h*\\S.*"
                    + "|\\d{1,6}\\h+[\\p{L}\\p{N}.'’ -]+\\h+(?:street|st|avenue|ave|road|rd|lane|ln|drive|dr|blvd|boulevard|court|ct)\\b\\.?(?=\\h|,|$).*"
                    + "|[\\p{L}.'’ -]*(?:gatan|vägen|gränd|stigen|torget|allén)\\h+\\d{1,5}[a-z]?(?=\\h|,|$).*)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.MULTILINE);

    private final EvaluationService evaluationService;

    public PdfEvaluationService(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    public Evaluation evaluate(MultipartFile pdf, String jobDescription) {
        if (pdf.isEmpty() || jobDescription.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a resume PDF and job description text.");
        }

        String resume;
        try (var document = Loader.loadPDF(pdf.getBytes())) {
            if (!document.getCurrentAccessPermission().canExtractContent()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The resume PDF restricts text extraction.");
            }
            var stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            resume = stripper.getText(document);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The resume file could not be read as a PDF.");
        }

        if (resume.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The resume PDF contains no extractable text.");
        }

        // Keep line boundaries for addresses and collapse layout spacing inside phone numbers.
        String normalizedResume = resume.replaceAll("\\h+", " ");
        return evaluationService.evaluate(redact(normalizedResume), redact(jobDescription));
    }

    private static String redact(String text) {
        String withoutAddresses = ADDRESS.matcher(text).replaceAll(REDACTED);
        String withoutEmails = EMAIL.matcher(withoutAddresses).replaceAll(REDACTED);
        return PHONE.matcher(withoutEmails).replaceAll(REDACTED);
    }
}
