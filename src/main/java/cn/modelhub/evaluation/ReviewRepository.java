package cn.modelhub.evaluation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

@Repository
class ReviewRepository {
    record Review(String id, String text, String label) {}

    private static final Set<String> LABELS = Set.of("pos", "neg", "neu");
    private final List<Review> reviews;

    ReviewRepository(@Value("${modelhub.reviews:}") String path) throws IOException {
        String csv = path.isBlank()
                ? new ClassPathResource("examples/reviews.csv").getContentAsString(StandardCharsets.UTF_8)
                : Files.readString(Path.of(path));
        reviews = parse(csv);
    }

    List<Review> findAll() {
        return reviews;
    }

    static List<Review> parse(String csv) throws IOException {
        if (csv.startsWith("\uFEFF")) csv = csv.substring(1);
        var rows = new ArrayList<Review>();
        var seen = new HashSet<String>();
        try (var parser = CSVParser.parse(csv, CSVFormat.RFC4180)) {
            var records = parser.iterator();
            if (!records.hasNext() || !records.next().toList().equals(List.of("id", "text", "label"))) {
                throw new IllegalArgumentException("Expected id,text,label");
            }
            while (records.hasNext()) {
                var record = records.next();
                if (record.size() != 3 || record.get(0).isBlank() || !seen.add(record.get(0))
                        || record.get(1).isBlank() || !LABELS.contains(record.get(2))) {
                    throw new IllegalArgumentException("Invalid or duplicate CSV record " + record.getRecordNumber());
                }
                rows.add(new Review(record.get(0), record.get(1), record.get(2)));
            }
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("No reviews");
        return List.copyOf(rows);
    }
}
