package in.th.transitops.config;

import in.th.transitops.entity.AppSettings;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Driver;
import in.th.transitops.entity.Expense;
import in.th.transitops.entity.FuelLog;
import in.th.transitops.entity.MaintenanceLog;
import in.th.transitops.entity.Role;
import in.th.transitops.entity.TrackingHistoryPoint;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Users;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.entity.VehicleDocument;
import in.th.transitops.service.SequenceGeneratorService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

@Component
@Order(1)
@RequiredArgsConstructor
public class MongoSequenceListener implements BeforeConvertCallback<Object> {

    private final SequenceGeneratorService sequenceGenerator;

    @Override
    public Object onBeforeConvert(Object entity, String collection) {
        switch (entity) {
            case Company c when c.getId() == 0L -> c.setId(sequenceGenerator.generateSequence("companies_seq"));
            case Users u when u.getId() == 0L -> u.setId(sequenceGenerator.generateSequence("users_seq"));
            case Role r when r.getId() == 0L -> r.setId(sequenceGenerator.generateSequence("roles_seq"));
            case AppSettings s when s.getId() == 0L -> s.setId(sequenceGenerator.generateSequence("app_settings_seq"));
            case Vehicle v when v.getId() == 0L -> v.setId(sequenceGenerator.generateSequence("vehicles_seq"));
            case Driver d when d.getId() == 0L -> d.setId(sequenceGenerator.generateSequence("drivers_seq"));
            case Trip t when t.getId() == 0L -> t.setId(sequenceGenerator.generateSequence("trips_seq"));
            case MaintenanceLog m when m.getId() == 0L -> m.setId(sequenceGenerator.generateSequence("maintenance_seq"));
            case FuelLog f when f.getId() == 0L -> f.setId(sequenceGenerator.generateSequence("fuel_logs_seq"));
            case Expense e when e.getId() == 0L -> e.setId(sequenceGenerator.generateSequence("expenses_seq"));
            case VehicleDocument vd when vd.getId() == 0L -> vd.setId(sequenceGenerator.generateSequence("vehicle_docs_seq"));
            case TrackingHistoryPoint th when th.getId() == 0L -> th.setId(sequenceGenerator.generateSequence("tracking_history_seq"));
            default -> {
            }
        }
        return entity;
    }
}
