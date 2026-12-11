package in.th.transitops.repos;

import in.th.transitops.entity.Users;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface UsersRepository extends MongoRepository<Users, Long> {
    Optional<Users> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Users> findByCompanyIdOrderByIdAsc(long companyId);

    Optional<Users> findByIdAndCompanyId(long id, long companyId);

    long countByCompanyId(long companyId);
}
