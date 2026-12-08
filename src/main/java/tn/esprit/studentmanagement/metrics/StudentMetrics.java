package tn.esprit.studentmanagement.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class StudentMetrics {
    private final Counter studentsCreated;

    public StudentMetrics(MeterRegistry meterRegistry) {
        this.studentsCreated = Counter.builder("students.created").description("Nombre total d'étudiants créés").register(meterRegistry);
    }

    public void studentCreated() {
        studentsCreated.increment();
    }
}