package in.th.transitops.repos;

import in.th.transitops.entity.Expense;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends MongoRepository<Expense, Long> {

    List<Expense> findByCompanyId(long companyId);

    Optional<Expense> findByIdAndCompanyId(long id, long companyId);
}
