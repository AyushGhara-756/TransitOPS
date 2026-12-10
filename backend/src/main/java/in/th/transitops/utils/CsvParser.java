package in.th.transitops.utils;

import com.opencsv.bean.CsvToBean;
import com.opencsv.bean.CsvToBeanBuilder;
import in.th.transitops.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class CsvParser {

    public <T> List<T> extractCsv(MultipartFile file, Class<T> clazz) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("A CSV file is required");
        }
        try (Reader reader = withoutBom(new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)))) {
            CsvToBean<T> csvToBean = new CsvToBeanBuilder<T>(reader)
                    .withType(clazz)
                    .withIgnoreLeadingWhiteSpace(true)
                    .build();
            return csvToBean.parse();
        } catch (IOException ex) {
            throw new BadRequestException("The CSV file could not be read");
        } catch (RuntimeException ex) {
            throw new BadRequestException("Invalid CSV file: " + ex.getMessage());
        }
    }

    private Reader withoutBom(Reader reader) throws IOException {
        PushbackReader pushback = new PushbackReader(reader, 1);
        int first = pushback.read();
        if (first != -1 && first != '\uFEFF') {
            pushback.unread(first);
        }
        return pushback;
    }
}
