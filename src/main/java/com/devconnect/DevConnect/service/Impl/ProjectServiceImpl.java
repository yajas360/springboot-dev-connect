package com.devconnect.DevConnect.service.Impl;

import com.devconnect.DevConnect.dto.project.CreateProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.PatchProjectRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectMemberRequestDTO;
import com.devconnect.DevConnect.dto.project.ProjectResponseDTO;
import com.devconnect.DevConnect.dto.project.UpdateProjectRequestDTO;
import com.devconnect.DevConnect.exception.DuplicateResourceException;
import com.devconnect.DevConnect.exception.ResourceNotFoundException;
import com.devconnect.DevConnect.model.Developer;
import com.devconnect.DevConnect.model.Project;
import com.devconnect.DevConnect.model.ProjectMember;
import com.devconnect.DevConnect.model.ProjectMemberRole;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.repository.ProjectRepository;
import com.devconnect.DevConnect.service.ProjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final DeveloperRepository developerRepository;
    private final SkillLookupHelper skillLookupHelper;

    public ProjectServiceImpl(
            ProjectRepository projectRepository,
            DeveloperRepository developerRepository,
            SkillLookupHelper skillLookupHelper) {
        this.projectRepository = projectRepository;
        this.developerRepository = developerRepository;
        this.skillLookupHelper = skillLookupHelper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponseDTO> getAllProjects() {
        return projectRepository.findAll()
                .stream()
                .map(ProjectResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectResponseDTO getProjectById(Long id) {
        return ProjectResponseDTO.from(findProjectOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponseDTO> getProjectsBySkill(String skill) {
        if (skill == null || skill.isBlank()) {
            throw new IllegalArgumentException("Skill query parameter must not be blank");
        }
        return projectRepository.findProjectsBySkill(skill.trim())
                .stream()
                .map(ProjectResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponseDTO> getProjectsByDeveloperId(Long developerId) {
        if (!developerRepository.existsById(developerId)) {
            throw new ResourceNotFoundException("Developer", "id", developerId);
        }
        return projectRepository.findProjectsByDeveloperId(developerId)
                .stream()
                .map(ProjectResponseDTO::from)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProjectResponseDTO createProject(CreateProjectRequestDTO dto) {
        Developer owner = findDeveloperOrThrow(dto.getOwnerId());
        String normalizedTitle = dto.getProjectTitle().trim();

        if (projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperId(
                normalizedTitle, owner.getDeveloperId())) {
            throw new DuplicateResourceException(
                    "Owner already has a project with title: " + normalizedTitle
            );
        }

        Project project = new Project();
        project.setProjectTitle(normalizedTitle);
        project.setDescription(dto.getDescription());
        project.setGithubUrl(dto.getGithubUrl());
        project.setOwner(owner);
        project.setTechStack(skillLookupHelper.resolveSkills(dto.getTechStackIds()));

        List<ProjectMember> resolvedMembers;
        if (dto.getMembers() != null) {
            resolvedMembers = resolveProjectMembers(project, dto.getMembers());
        } else {
            resolvedMembers = new ArrayList<>();
            resolvedMembers.add(new ProjectMember(owner, project, ProjectMemberRole.OWNER));
        }
        project.addMembers(resolvedMembers);

        Project saved = projectRepository.save(project);
        return ProjectResponseDTO.from(saved);
    }

    @Override
    @Transactional
    public ProjectResponseDTO replaceProject(Long id, UpdateProjectRequestDTO dto) {
        Project existing = findProjectOrThrow(id);
        Developer owner = findDeveloperOrThrow(dto.getOwnerId());
        String normalizedTitle = dto.getProjectTitle().trim();

        if (projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperIdAndProjectIdNot(
                normalizedTitle, owner.getDeveloperId(), id)) {
            throw new DuplicateResourceException(
                    "Owner already has another project with title: " + normalizedTitle
            );
        }

        existing.setProjectTitle(normalizedTitle);
        existing.setDescription(dto.getDescription());
        existing.setGithubUrl(dto.getGithubUrl());
        existing.setOwner(owner);
        existing.setTechStack(skillLookupHelper.resolveSkills(dto.getTechStackIds()));

        replaceMembers(existing, dto.getMembers());

        Project saved = projectRepository.save(existing);
        return ProjectResponseDTO.from(saved);
    }

    @Override
    @Transactional
    public ProjectResponseDTO updateProject(Long id, PatchProjectRequestDTO dto) {
        Project existing = findProjectOrThrow(id);

        String targetTitle = existing.getProjectTitle();
        if (dto.getProjectTitle() != null) {
            if (dto.getProjectTitle().isBlank()) {
                throw new IllegalArgumentException("Project title must not be blank");
            }
            targetTitle = dto.getProjectTitle().trim();
        }

        Developer targetOwner = existing.getOwner();
        if (dto.getOwnerId() != null) {
            targetOwner = findDeveloperOrThrow(dto.getOwnerId());
        }

        if ((dto.getProjectTitle() != null || dto.getOwnerId() != null)
                && projectRepository.existsByProjectTitleIgnoreCaseAndOwnerDeveloperIdAndProjectIdNot(
                        targetTitle, targetOwner.getDeveloperId(), id)) {
            throw new DuplicateResourceException(
                    "Owner already has another project with title: " + targetTitle
            );
        }

        existing.setProjectTitle(targetTitle);
        existing.setOwner(targetOwner);

        if (dto.getDescription() != null) {
            if (dto.getDescription().isBlank()) {
                throw new IllegalArgumentException("Description must not be blank");
            }
            existing.setDescription(dto.getDescription());
        }
        if (dto.getGithubUrl() != null) {
            existing.setGithubUrl(dto.getGithubUrl());
        }
        if (dto.getTechStackIds() != null) {
            existing.setTechStack(skillLookupHelper.resolveSkills(dto.getTechStackIds()));
        }
        if (dto.getMembers() != null) {
            replaceMembers(existing, dto.getMembers());
        }

        Project saved = projectRepository.save(existing);
        return ProjectResponseDTO.from(saved);
    }

    private Project findProjectOrThrow(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", "id", id));
    }

    private Developer findDeveloperOrThrow(Long developerId) {
        return developerRepository.findById(developerId)
                .orElseThrow(() -> new ResourceNotFoundException("Developer", "id", developerId));
    }

    private void replaceMembers(Project project, List<ProjectMemberRequestDTO> memberDtos) {
        if (project.getMembers() != null && !project.getMembers().isEmpty()) {
            project.getMembers().clear();
            // Flush orphan deletes before inserting replacements to respect (developer_id, project_id) UC.
            projectRepository.saveAndFlush(project);
        }
        if (memberDtos != null && !memberDtos.isEmpty()) {
            project.addMembers(resolveProjectMembers(project, memberDtos));
        }
    }

    private List<ProjectMember> resolveProjectMembers(
            Project project, List<ProjectMemberRequestDTO> memberDtos) {
        List<ProjectMember> members = new ArrayList<>();
        Set<Long> seenDeveloperIds = new HashSet<>();

        for (ProjectMemberRequestDTO memberDto : memberDtos) {
            Long devId = memberDto.getDeveloperId();
            if (!seenDeveloperIds.add(devId)) {
                throw new DuplicateResourceException(
                        "Duplicate member developerId in project members: " + devId
                );
            }
            Developer memberDev = findDeveloperOrThrow(devId);
            members.add(new ProjectMember(memberDev, project, memberDto.getRole()));
        }
        return members;
    }
}
