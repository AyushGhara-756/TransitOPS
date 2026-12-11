package in.th.transitops.service;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Updates;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SequenceGeneratorService {

    private final MongoDatabaseFactory mongoDatabaseFactory;

    public long generateSequence(String seqName) {
        Document counter = mongoDatabaseFactory.getMongoDatabase()
                .getCollection("database_sequences")
                .findOneAndUpdate(
                        Filters.eq("_id", seqName),
                        Updates.inc("seq", 1L),
                        new FindOneAndUpdateOptions()
                                .returnDocument(ReturnDocument.AFTER)
                                .upsert(true)
                );
        if (counter == null) {
            return 1L;
        }
        Number seq = counter.get("seq", Number.class);
        return seq != null ? seq.longValue() : 1L;
    }
}
