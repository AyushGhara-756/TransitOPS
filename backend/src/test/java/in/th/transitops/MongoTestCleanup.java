package in.th.transitops;

import in.th.transitops.config.DataSeeder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

@Component
public class MongoTestCleanup {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private DataSeeder dataSeeder;

    public void resetAndSeed() {
        for (String collection : mongoTemplate.getCollectionNames()) {
            if (!collection.startsWith("system.")) {
                mongoTemplate.remove(new Query(), collection);
            }
        }
        dataSeeder.run();
    }
}
