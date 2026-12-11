package in.th.transitops.repos;

import in.th.transitops.entity.Role;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface RoleRepository extends MongoRepository<Role, Long> {

    Optional<Role> findByName(String name);

    boolean existsByName(String name);
}
