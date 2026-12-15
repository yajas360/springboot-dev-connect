package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.developer.CreateDeveloperRequestDTO;
import com.devconnect.DevConnect.dto.developer.DeveloperResponseDTO;
import com.devconnect.DevConnect.dto.developer.PatchDeveloperRequestDTO;
import com.devconnect.DevConnect.dto.developer.UpdateDeveloperRequestDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.service.DeveloperService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class DeveloperServiceImpl implements DeveloperService {

    private final DeveloperRepository developerRepository;
    private final SkillLookupHelper skillLookupHelper;

    public DeveloperServiceImpl(
            DeveloperRepository developerRepository,
            SkillLookupHelper skillLookupHelper) {
        this.developerRepository = developerRepository;
        this.skillLookupHelper = skillLookupHelper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeveloperResponseDTO> getAllDevelopers() {
        return developerRepository.findAll()
                .stream()
                .map(DeveloperResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public DeveloperResponseDTO getDeveloperById(Long developerId) {
        Developer developer = findDeveloperOrThrow(developerId);
        return DeveloperResponseDTO.from(developer);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeveloperResponseDTO> getDevelopersBySkill(String skill, String name) {
        if (skill == null || skill.isBlank()) {
            throw new IllegalArgumentException("Skill query parameter must not be blank");
        }
        String trimmedSkill = skill.trim();
        List<Developer> matches = (name != null && !name.isBlank())
                ? developerRepository.getDeveloperBySkillAndName(trimmedSkill, name.trim())
                : developerRepository.getDeveloperBySkill(trimmedSkill);

        return matches.stream()
                .map(DeveloperResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DeveloperResponseDTO createDeveloper(CreateDeveloperRequestDTO dto) {
        if (developerRepository.existsByEmailOrPhoneNumber(dto.getEmail(), dto.getPhoneNumber())) {
            throw new DuplicateResourceException(
                    "A developer with the given email or phone number already exists"
            );
        }

        Developer newDeveloper = new Developer();
        newDeveloper.setName(dto.getName());
        newDeveloper.setEmail(dto.getEmail());
        newDeveloper.setPhoneNumber(dto.getPhoneNumber());
        newDeveloper.setBio(dto.getBio());
        newDeveloper.setGitHubURL(dto.getGithubUrl());
        newDeveloper.setLinkedInURL(dto.getLinkedInUrl());
        newDeveloper.setYearsOfExperience(dto.getYearsOfExperience());
        newDeveloper.setSkills(skillLookupHelper.resolveSkills(dto.getSkillIds()));

        Developer savedDeveloper = developerRepository.save(newDeveloper);
        return DeveloperResponseDTO.from(savedDeveloper);
    }

    @Override
    @Transactional
    public DeveloperResponseDTO replaceDeveloper(Long developerId, UpdateDeveloperRequestDTO dto) {
        Developer existing = findDeveloperOrThrow(developerId);
        validateUniqueContactForUpdate(developerId, dto.getEmail(), dto.getPhoneNumber());

        existing.setName(dto.getName());
        existing.setEmail(dto.getEmail());
        existing.setPhoneNumber(dto.getPhoneNumber());
        existing.setBio(dto.getBio());
        existing.setGitHubURL(dto.getGithubUrl());
        existing.setLinkedInURL(dto.getLinkedInUrl());
        existing.setYearsOfExperience(dto.getYearsOfExperience());
        existing.setSkills(skillLookupHelper.resolveSkills(dto.getSkillIds()));

        Developer savedDeveloper = developerRepository.save(existing);
        return DeveloperResponseDTO.from(savedDeveloper);
    }

    @Override
    @Transactional
    public DeveloperResponseDTO updateDeveloper(Long developerId, PatchDeveloperRequestDTO dto) {
        Developer existing = findDeveloperOrThrow(developerId);

        if (dto.getName() != null) {
            if (dto.getName().isBlank()) {
                throw new IllegalArgumentException("Name must not be blank");
            }
            existing.setName(dto.getName());
        }
        if (dto.getEmail() != null) {
            if (dto.getEmail().isBlank()) {
                throw new IllegalArgumentException("Email must not be blank");
            }
            if (developerRepository.existsByEmailAndDeveloperIdNot(dto.getEmail(), developerId)) {
                throw new DuplicateResourceException("A developer with this email already exists");
            }
            existing.setEmail(dto.getEmail());
        }
        if (dto.getPhoneNumber() != null) {
            if (dto.getPhoneNumber().isBlank()) {
                throw new IllegalArgumentException("Phone number must not be blank");
            }
            if (developerRepository.existsByPhoneNumberAndDeveloperIdNot(dto.getPhoneNumber(), developerId)) {
                throw new DuplicateResourceException("A developer with this phone number already exists");
            }
            existing.setPhoneNumber(dto.getPhoneNumber());
        }
        if (dto.getBio() != null) {
            if (dto.getBio().isBlank()) {
                throw new IllegalArgumentException("Bio must not be blank");
            }
            existing.setBio(dto.getBio());
        }
        if (dto.getGithubUrl() != null) {
            existing.setGitHubURL(dto.getGithubUrl());
        }
        if (dto.getLinkedInUrl() != null) {
            existing.setLinkedInURL(dto.getLinkedInUrl());
        }
        if (dto.getYearsOfExperience() != null) {
            existing.setYearsOfExperience(dto.getYearsOfExperience());
        }
        if (dto.getSkillIds() != null) {
            existing.setSkills(skillLookupHelper.resolveSkills(dto.getSkillIds()));
        }

        Developer savedDeveloper = developerRepository.save(existing);
        return DeveloperResponseDTO.from(savedDeveloper);
    }

    private Developer findDeveloperOrThrow(Long developerId) {
        return developerRepository.findById(developerId)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", developerId));
    }

    private void validateUniqueContactForUpdate(Long developerId, String email, String phoneNumber) {
        if (developerRepository.existsByEmailAndDeveloperIdNot(email, developerId)) {
            throw new DuplicateResourceException("A developer with this email already exists");
        }
        if (developerRepository.existsByPhoneNumberAndDeveloperIdNot(phoneNumber, developerId)) {
            throw new DuplicateResourceException("A developer with this phone number already exists");
        }
    }
}
