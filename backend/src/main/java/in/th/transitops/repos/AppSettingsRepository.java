package in.th.transitops.repos;

import in.th.transitops.entity.AppSettings;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface AppSettingsRepository extends MongoRepository<AppSettings, Long> {
    Optional<AppSettings> findByCompanyId(long companyId);
}
