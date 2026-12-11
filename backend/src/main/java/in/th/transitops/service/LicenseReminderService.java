package in.th.transitops.service;

import in.th.transitops.dto.DriverResponse;
import in.th.transitops.dto.ReminderResponse;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Driver;
import in.th.transitops.repos.CompanyRepository;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LicenseReminderService {

    private final DriverRepository driverRepository;
    private final CompanyRepository companyRepository;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final TenantContext tenantContext;

    @Value("${app.reminders.enabled:false}")
    private boolean enabled;

    @Value("${app.reminders.recipient:}")
    private String recipient;

    @Value("${app.reminders.days:30}")
    private int reminderDays;

    public List<DriverResponse> expiringLicenses(int days) {
        int safeDays = Math.max(1, Math.min(days, 365));
        LocalDate today = LocalDate.now();
        long companyId = tenantContext.currentCompanyId();
        return driverRepository.findByCompanyIdAndExpiryBetweenOrderByExpiryAsc(
                        companyId, today, today.plusDays(safeDays)).stream()
                .map(DriverResponse::fromEntity)
                .toList();
    }

    public ReminderResponse sendNow() {
        long companyId = tenantContext.currentCompanyId();
        List<Driver> drivers = expiringDriverEntitiesForCompany(companyId, reminderDays);
        return sendReminderForDrivers(drivers, recipient);
    }

    @Scheduled(cron = "${app.reminders.cron:0 0 8 * * *}")
    public void scheduledReminder() {
        if (!enabled) {
            return;
        }
        int safeDays = Math.max(1, Math.min(reminderDays, 365));
        LocalDate today = LocalDate.now();
        List<Driver> allExpiring = driverRepository.findByExpiryBetweenOrderByExpiryAsc(today, today.plusDays(safeDays));
        allExpiring.stream()
                .collect(java.util.stream.Collectors.groupingBy(Driver::getCompanyId))
                .forEach((companyId, drivers) -> {
                    String targetEmail = companyRepository.findById(companyId)
                            .map(Company::getContactEmail)
                            .orElse(null);
                    String to = (targetEmail != null && !targetEmail.isBlank()) ? targetEmail : recipient;
                    sendReminderForDrivers(drivers, to);
                });
    }

    private ReminderResponse sendReminderForDrivers(List<Driver> drivers, String toAddress) {
        if (drivers.isEmpty()) {
            return new ReminderResponse(0, false, "No driving licenses are expiring in the reminder window");
        }
        if (!enabled) {
            return new ReminderResponse(drivers.size(), false,
                    "Email reminders are disabled; set app.reminders.enabled=true to send them");
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return new ReminderResponse(drivers.size(), false,
                    "No JavaMailSender is configured; set spring.mail.* properties to send reminders");
        }
        if (toAddress == null || toAddress.isBlank()) {
            return new ReminderResponse(drivers.size(), false,
                    "No reminder recipient is configured; set app.reminders.recipient");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toAddress);
        message.setSubject("TransitOPS: driving licenses expiring soon");
        message.setText(buildBody(drivers));
        try {
            sender.send(message);
            return new ReminderResponse(drivers.size(), true, "License reminder email sent");
        } catch (MailException ex) {
            log.warn("Could not send license reminder email", ex);
            return new ReminderResponse(drivers.size(), false, "License reminder email could not be sent");
        }
    }

    private List<Driver> expiringDriverEntitiesForCompany(long companyId, int days) {
        int safeDays = Math.max(1, Math.min(days, 365));
        LocalDate today = LocalDate.now();
        return driverRepository.findByCompanyIdAndExpiryBetweenOrderByExpiryAsc(
                companyId, today, today.plusDays(safeDays));
    }

    private String buildBody(List<Driver> drivers) {
        StringBuilder body = new StringBuilder("The following driving licenses expire soon:\n\n");
        for (Driver driver : drivers) {
            body.append("- ")
                    .append(driver.getName())
                    .append(" (")
                    .append(driver.getLicenseNo())
                    .append(") expires ")
                    .append(driver.getExpiry())
                    .append('\n');
        }
        return body.toString();
    }
}
