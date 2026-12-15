package com.devconnect.DevConnect.config;

import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.SkillRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds default skills into an empty database so Developer and Project skill IDs
 * can be referenced immediately after startup.
 */
@Component
public class SkillSeeder implements CommandLineRunner {

    private final SkillRepository skillRepository;

    public SkillSeeder(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    @Override
    public void run(String... args) {
        if (skillRepository.count() > 0) {
            return;
        }
        List<Skill> defaultSkills = List.of(
                new Skill("Java", "Backend"),
                new Skill("Spring Boot", "Backend"),
                new Skill("PostgreSQL", "Database"),
                new Skill("React", "Frontend"),
                new Skill("TypeScript", "Frontend"),
                new Skill("Docker", "DevOps"),
                new Skill("Python", "Backend"),
                new Skill("Kubernetes", "DevOps")
        );
        skillRepository.saveAll(defaultSkills);
    }
}
