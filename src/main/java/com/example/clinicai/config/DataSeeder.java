package com.example.clinicai.config;

import com.example.clinicai.domain.Provider;
import com.example.clinicai.domain.Slot;
import com.example.clinicai.repo.ProviderRepository;
import com.example.clinicai.repo.SlotRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Demo data: 3 providers with half-hour weekday slots for the next 14 days (only if the DB is empty). */
@Component
public class DataSeeder implements CommandLineRunner {

    private final ProviderRepository providers;
    private final SlotRepository slots;
    private final ZoneId zone;

    public DataSeeder(ProviderRepository providers, SlotRepository slots, AppProperties props) {
        this.providers = providers;
        this.slots = slots;
        this.zone = ZoneId.of(props.clinic().timezone());
    }

    @Override
    public void run(String... args) {
        if (providers.count() > 0) return;
        List<Provider> ps = providers.saveAll(List.of(
            new Provider("Dr. A. Rao", "General Medicine"),
            new Provider("Dr. S. Mehta", "Cardiology"),
            new Provider("Dr. L. Fernandes", "Dermatology")));
        List<Slot> all = new ArrayList<>();
        LocalDate day = LocalDate.now(zone).plusDays(1);
        for (int i = 0; i < 14; i++, day = day.plusDays(1)) {
            if (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            for (Provider p : ps) {
                for (LocalTime t = LocalTime.of(9, 0); t.isBefore(LocalTime.of(17, 0)); t = t.plusMinutes(30)) {
                    var start = day.atTime(t).atZone(zone).toInstant();
                    all.add(new Slot(p, start, start.plusSeconds(1800)));
                }
            }
        }
        slots.saveAll(all);
    }
}
