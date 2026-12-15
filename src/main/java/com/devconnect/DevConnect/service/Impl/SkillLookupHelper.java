package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.SkillRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared helper for resolving Skill entities from IDs in service implementations.
 */
@Component
public class SkillLookupHelper {

    private final SkillRepository skillRepository;

    public SkillLookupHelper(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    public List<Skill> resolveSkills(List<Long> skillIds) {
        if (skillIds == null || skillIds.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>(skillIds);
        List<Skill> resolved = new ArrayList<>();
        for (Long skillId : uniqueIds) {
            if (skillId == null) {
                throw new IllegalArgumentException("Skill ID entries must not be null");
            }
            Skill skill = skillRepository.findById(skillId)
                    .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", skillId));
            resolved.add(skill);
        }
        return resolved;
    }
}
