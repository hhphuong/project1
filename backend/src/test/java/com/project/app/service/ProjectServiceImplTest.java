package com.project.app.service;

import com.project.app.common.exception.BusinessException;
import com.project.app.common.exception.ErrorCode;
import com.project.app.common.exception.ResourceNotFoundException;
import com.project.app.dto.request.AddProjectMembersRequest;
import com.project.app.dto.request.CreateProjectRequest;
import com.project.app.dto.request.UpdateProjectRequest;
import com.project.app.dto.request.UpdateProjectStatusRequest;
import com.project.app.dto.response.AddProjectMembersResponse;
import com.project.app.dto.response.CreateProjectResponse;
import com.project.app.dto.response.ProjectDetailResponse;
import com.project.app.dto.response.ProjectListResponse;
import com.project.app.dto.response.ProjectSummaryResponse;
import com.project.app.dto.response.RemoveProjectMemberResponse;
import com.project.app.entity.Department;
import com.project.app.entity.Project;
import com.project.app.entity.ProjectMember;
import com.project.app.entity.ProjectMemberId;
import com.project.app.entity.User;
import com.project.app.mapper.ProjectMapper;
import com.project.app.repository.DailyLogDetailRepository;
import com.project.app.repository.ProjectMemberRepository;
import com.project.app.repository.ProjectRepository;
import com.project.app.repository.UserRepository;
import com.project.app.security.CurrentUser;
import com.project.app.security.CurrentUserProvider;
import com.project.app.service.impl.ProjectServiceImpl;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceImplTest {

    private static final Long PROJECT_ID = 10L;

    private static final CurrentUser STAFF = new CurrentUser(2L, "suzuki haruka", "鈴木 春香", "STAFF", 1);
    private static final CurrentUser MANAGER = new CurrentUser(1L, "sato kenji", "佐藤 健司", "MANAGER", 1);

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DailyLogDetailRepository dailyLogDetailRepository;

    @Spy
    private ProjectMapper projectMapper = new ProjectMapper();

    @InjectMocks
    private ProjectServiceImpl projectService;

    @Test
    void getProjectDetail_shouldReturnDetail_whenStaffIsMember() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(PROJECT_ID, 2L))
                .thenReturn(true);
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(1L, "sato kenji", "佐藤 健司", true),
                member(2L, "suzuki haruka", "鈴木 春香", false)));

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.getProjectId()).isEqualTo(PROJECT_ID);
        assertThat(result.getProjectCode()).isEqualTo("PRJ-001");
        assertThat(result.getProjectName()).isEqualTo("Hệ thống HR");
        assertThat(result.isActive()).isTrue();
        assertThat(result.isCanAddMember()).isFalse();
        assertThat(result.getMembers()).hasSize(2);
        assertThat(result.getMembers().get(0).getUserId()).isEqualTo(1L);
        assertThat(result.getMembers().get(0).getFullname()).isEqualTo("佐藤 健司");
        assertThat(result.getMembers().get(0).getDepartmentName()).isEqualTo("開発部");
        assertThat(result.getMembers().get(0).isManager()).isTrue();
        assertThat(result.getMembers().get(1).isManager()).isFalse();
    }

    @Test
    void getProjectDetail_shouldThrowForbiddenAccess_whenStaffIsNotMember() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(PROJECT_ID, 2L))
                .thenReturn(false);

        assertThatThrownBy(() -> projectService.getProjectDetail(PROJECT_ID))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });

        verify(projectMemberRepository, never()).findActiveMembersWithUser(anyLong());
    }

    @Test
    void getProjectDetail_shouldThrowResourceNotFound_whenProjectMissingOrSoftDeleted() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.getProjectDetail(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with projectId : '999'");

        verify(projectMemberRepository, never()).findActiveMembersWithUser(anyLong());
    }

    @Test
    void getProjectDetail_shouldAllowManagerToViewOnly_whenNotMember() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(2L, "suzuki haruka", "鈴木 春香", false)));

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        // MANAGER xem được mọi dự án, nhưng không quản lý dự án này -> chỉ xem.
        assertThat(result.isCanAddMember()).isFalse();
        assertThat(result.isCanManageProject()).isFalse();
        assertThat(result.getMembers()).hasSize(1);
        verify(projectMemberRepository, never())
                .existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(anyLong(), anyLong());
    }

    @Test
    void getProjectDetail_shouldReturnEmptyMembers_whenProjectHasNoActiveMembers() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of());

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.getMembers()).isEmpty();
    }

    // ---------------------------------------------------------------------------------------------
    // API-12: getProjects (SCR-04)
    // ---------------------------------------------------------------------------------------------

    @Test
    void getProjects_shouldFilterByCurrentUser_whenStaff() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.searchProjects(eq(2L), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 6), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(
                        member(1L, "sato kenji", "佐藤 健司", true),
                        member(2L, "suzuki haruka", "鈴木 春香", false)));

        ProjectListResponse result = projectService.getProjects(null, null, null, null, null, 1, 6);

        assertThat(result.isCanCreateProject()).isFalse();
        assertThat(result.getProjects()).hasSize(1);
        ProjectSummaryResponse card = result.getProjects().get(0);
        assertThat(card.getProjectId()).isEqualTo(PROJECT_ID);
        assertThat(card.getProjectCode()).isEqualTo("PRJ-001");
        assertThat(card.isActive()).isTrue();
        assertThat(card.isManager()).isFalse();
        assertThat(card.getMemberCount()).isEqualTo(2);
        assertThat(card.getMemberPreviews()).extracting("fullname")
                .containsExactly("佐藤 健司", "鈴木 春香");
        assertThat(result.getPagination().getPage()).isEqualTo(1);
        assertThat(result.getPagination().getSize()).isEqualTo(6);
        assertThat(result.getPagination().getTotalElements()).isEqualTo(1);
        assertThat(result.getPagination().getTotalPages()).isEqualTo(1);
    }

    @Test
    void getProjects_shouldNotFilterByMember_andAllowCreate_whenManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 6), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(member(1L, "sato kenji", "佐藤 健司", true)));

        ProjectListResponse result = projectService.getProjects(null, null, null, null, null, 1, 6);

        assertThat(result.isCanCreateProject()).isTrue();
        assertThat(result.getProjects().get(0).isManager()).isTrue();
    }

    @Test
    void getProjects_shouldFilterByMember_whenManagerRequestsMemberOnly() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(eq(1L), isNull(), isNull(), eq(Boolean.TRUE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 100), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(member(1L, "sato kenji", "佐藤 健司", true)));

        ProjectListResponse result = projectService.getProjects(null, true, true, null, null, 1, 100);

        assertThat(result.getProjects()).hasSize(1);
        verify(projectRepository).searchProjects(eq(1L), isNull(), isNull(), eq(Boolean.TRUE), any(Pageable.class));
    }

    @Test
    void getProjects_shouldFilterByProjectManager_whenManagerRequestsManagedOnly() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), eq(1L), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 6), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(member(1L, "sato kenji", "佐藤 健司", true)));

        ProjectListResponse result = projectService.getProjects(null, null, null, true, null, 1, 6);

        assertThat(result.getProjects()).hasSize(1);
        assertThat(result.getProjects().get(0).isManager()).isTrue();
        assertThat(result.getPagination().getTotalElements()).isEqualTo(1);
    }

    @Test
    void getProjects_shouldCombineManagedOnly_withKeywordAndStatus() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), eq(1L), eq("HR"), eq(Boolean.TRUE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 6), 0));

        ProjectListResponse result = projectService.getProjects(" HR ", true, false, true, null, 1, 6);

        assertThat(result.getProjects()).isEmpty();
        verify(projectRepository)
                .searchProjects(isNull(), eq(1L), eq("HR"), eq(Boolean.TRUE), any(Pageable.class));
    }

    @Test
    void getProjects_shouldReturnEmpty_whenStaffRequestsManagedOnly() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);

        ProjectListResponse result = projectService.getProjects(null, null, null, true, null, 1, 6);

        assertThat(result.getProjects()).isEmpty();
        assertThat(result.getPagination().getTotalElements()).isZero();
        assertThat(result.getPagination().getPage()).isEqualTo(1);
        verify(projectRepository, never()).searchProjects(any(), any(), any(), any(), any());
    }

    @Test
    void getProjects_shouldStillFilterStaff_whenMemberOnlyFalse() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.searchProjects(eq(2L), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 6), 0));

        projectService.getProjects(null, null, false, null, null, 1, 6);

        verify(projectRepository).searchProjects(eq(2L), isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void getProjects_shouldLimitPreviewsToThree_butCountAllMembers() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(project()), PageRequest.of(0, 6), 1));
        when(projectMemberRepository.findActiveMembersWithUserByProjectIds(List.of(PROJECT_ID)))
                .thenReturn(List.of(
                        member(1L, "a", "佐藤 健司", false),
                        member(2L, "b", "鈴木 春香", false),
                        member(3L, "c", "高橋 一郎", false),
                        member(4L, "d", "田中 花子", false),
                        member(5L, "e", "伊藤 次郎", false)));

        ProjectSummaryResponse card = projectService.getProjects(null, null, null, null, null, 1, 6).getProjects().get(0);

        assertThat(card.getMemberCount()).isEqualTo(5);
        assertThat(card.getMemberPreviews()).hasSize(3);
        assertThat(card.isManager()).isFalse();
    }

    @Test
    void getProjects_shouldTrimKeyword_escapeLikeChars_andPassIsActive() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), eq("A!_1!%"), eq(Boolean.FALSE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 6), 0));

        ProjectListResponse result = projectService.getProjects("  A_1%  ", false, null, null, null, 2, 6);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(projectRepository).searchProjects(isNull(), isNull(), eq("A!_1!%"), eq(Boolean.FALSE),
                pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(6);
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("projectCode")).isNotNull();

        assertThat(result.getProjects()).isEmpty();
        verify(projectMemberRepository, never()).findActiveMembersWithUserByProjectIds(any());
    }

    @Test
    void getProjects_shouldSortNewestFirst_whenSortIsNewest() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 6), 0));

        projectService.getProjects(null, null, null, null, "NEWEST", 1, 6);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(projectRepository).searchProjects(isNull(), isNull(), isNull(), isNull(), pageableCaptor.capture());
        List<Sort.Order> orders = pageableCaptor.getValue().getSort().toList();
        assertThat(orders).extracting(Sort.Order::getProperty).containsExactly("createdAt", "projectId");
        assertThat(orders).allMatch(Sort.Order::isDescending);
    }

    @Test
    void getProjects_shouldSortByCodeAsc_whenSortIsCodeIgnoringCase() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 6), 0));

        projectService.getProjects(null, null, null, null, "code", 1, 6);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(projectRepository).searchProjects(isNull(), isNull(), isNull(), isNull(), pageableCaptor.capture());
        Sort.Order order = pageableCaptor.getValue().getSort().getOrderFor("projectCode");
        assertThat(order).isNotNull();
        assertThat(order.isAscending()).isTrue();
    }

    @Test
    void getProjects_shouldThrowValidationError_whenSortInvalid() {
        assertValidationError(() -> projectService.getProjects(null, null, null, null, "OLDEST", 1, 6));
        verify(projectRepository, never()).searchProjects(any(), any(), any(), any(), any());
    }

    @Test
    void getProjects_shouldTreatBlankKeywordAsNoFilter_andUseDefaultSize() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.searchProjects(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        ProjectListResponse result = projectService.getProjects("   ", null, null, null, null, null, null);

        assertThat(result.getPagination().getPage()).isEqualTo(1);
        assertThat(result.getPagination().getSize()).isEqualTo(10);
        assertThat(result.getPagination().getTotalPages()).isZero();
    }

    @Test
    void getProjects_shouldThrowValidationError_whenKeywordTooLong() {
        String longKeyword = "a".repeat(101);

        assertValidationError(() -> projectService.getProjects(longKeyword, null, null, null, null, 1, 6));
        verify(projectRepository, never()).searchProjects(any(), any(), any(), any(), any());
    }

    @Test
    void getProjects_shouldThrowValidationError_whenPageOrSizeInvalid() {
        assertValidationError(() -> projectService.getProjects(null, null, null, null, null, 0, 6));
        assertValidationError(() -> projectService.getProjects(null, null, null, null, null, 1, 0));
        assertValidationError(() -> projectService.getProjects(null, null, null, null, null, 1, 101));
        verify(projectRepository, never()).searchProjects(any(), any(), any(), any(), any());
    }

    // ---------------------------------------------------------------------------------------------
    // API-16: addMembers (POP-03)
    // ---------------------------------------------------------------------------------------------

    @Test
    void addMembers_shouldThrowForbidden_whenStaff() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);

        assertThatThrownBy(() -> projectService.addMembers(PROJECT_ID, addRequest(4L)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });
        verify(projectRepository, never()).findByProjectIdAndDeletedAtIsNull(anyLong());
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void addMembers_shouldThrowNotFound_whenProjectMissingOrSoftDeleted() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.addMembers(999L, addRequest(4L)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with projectId : '999'");
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void addMembers_shouldThrowValidationError_whenProjectInactive() {
        Project inactive = project();
        inactive.setIsActive(false);
        givenProjectManagerOf(inactive);

        assertValidationError(() -> projectService.addMembers(PROJECT_ID, addRequest(4L)));
        verify(userRepository, never()).findByUserIdAndDeletedAtIsNull(anyLong());
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void addMembers_shouldThrowValidationError_whenUserIdDuplicatedInRequest() {
        givenProjectManagerOf(project());

        assertValidationError(() -> projectService.addMembers(PROJECT_ID, addRequest(4L, 4L)));
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void addMembers_shouldThrowNotFound_whenUserMissingOrSoftDeleted() {
        givenProjectManagerOf(project());
        when(userRepository.findByUserIdAndDeletedAtIsNull(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.addMembers(PROJECT_ID, addRequest(77L)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with userId : '77'");
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void addMembers_shouldInsertNewMember_whenNeverJoined() {
        givenProjectManagerOf(project());
        when(userRepository.findByUserIdAndDeletedAtIsNull(4L)).thenReturn(Optional.of(user(4L)));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 4L))).thenReturn(Optional.empty());

        AddProjectMembersResponse result = projectService.addMembers(PROJECT_ID, addRequest(4L));

        assertThat(result.getProjectId()).isEqualTo(PROJECT_ID);
        assertThat(result.getAddedCount()).isEqualTo(1);
        List<ProjectMember> saved = captureSaved();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getId()).isEqualTo(new ProjectMemberId(PROJECT_ID, 4L));
        assertThat(saved.get(0).getIsManager()).isFalse();
        assertThat(saved.get(0).getDeletedAt()).isNull();
    }

    @Test
    void addMembers_shouldRestoreSoftDeletedMember_asNormalMember_insteadOfInsert() {
        givenProjectManagerOf(project());
        when(userRepository.findByUserIdAndDeletedAtIsNull(5L)).thenReturn(Optional.of(user(5L)));
        ProjectMember softDeleted = ProjectMember.builder()
                .id(new ProjectMemberId(PROJECT_ID, 5L))
                .isManager(true)
                .build();
        softDeleted.setDeletedAt(LocalDateTime.of(2026, 10, 1, 9, 0));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 5L)))
                .thenReturn(Optional.of(softDeleted));

        AddProjectMembersResponse result = projectService.addMembers(PROJECT_ID, addRequest(5L));

        assertThat(result.getAddedCount()).isEqualTo(1);
        List<ProjectMember> saved = captureSaved();
        assertThat(saved).containsExactly(softDeleted);
        assertThat(softDeleted.getDeletedAt()).isNull();
        assertThat(softDeleted.getIsManager()).isFalse();
    }

    @Test
    void addMembers_shouldThrowDuplicate_andSaveNothing_whenAnyMemberAlreadyActive() {
        givenProjectManagerOf(project());
        when(userRepository.findByUserIdAndDeletedAtIsNull(4L)).thenReturn(Optional.of(user(4L)));
        when(userRepository.findByUserIdAndDeletedAtIsNull(2L)).thenReturn(Optional.of(user(2L)));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 4L))).thenReturn(Optional.empty());
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 2L)))
                .thenReturn(Optional.of(member(2L, "suzuki haruka", "鈴木 春香", false)));

        assertThatThrownBy(() -> projectService.addMembers(PROJECT_ID, addRequest(4L, 2L)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE_PROJECT_MEMBER);
                });
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void addMembers_shouldThrowDuplicate_whenConcurrentInsertViolatesPrimaryKey() {
        givenProjectManagerOf(project());
        when(userRepository.findByUserIdAndDeletedAtIsNull(4L)).thenReturn(Optional.of(user(4L)));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 4L))).thenReturn(Optional.empty());
        when(projectMemberRepository.saveAllAndFlush(anyList()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        assertThatThrownBy(() -> projectService.addMembers(PROJECT_ID, addRequest(4L)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.DUPLICATE_PROJECT_MEMBER));
    }

    @Test
    void addMembers_shouldThrowForbidden_whenManagerIsNotProjectManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.empty());

        assertForbidden(() -> projectService.addMembers(PROJECT_ID, addRequest(4L)));
        verify(userRepository, never()).findByUserIdAndDeletedAtIsNull(anyLong());
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void addMembers_shouldThrowValidationError_whenRequestingManagerRole() {
        givenProjectManagerOf(project());
        AddProjectMembersRequest request = AddProjectMembersRequest.builder()
                .members(List.of(AddProjectMembersRequest.MemberItem.builder()
                        .userId(4L)
                        .isManager(true)
                        .build()))
                .build();

        assertValidationError(() -> projectService.addMembers(PROJECT_ID, request));
        verify(userRepository, never()).findByUserIdAndDeletedAtIsNull(anyLong());
        verify(projectMemberRepository, never()).saveAllAndFlush(anyList());
    }

    // ---------------------------------------------------------------------------------------------
    // API-17: removeMember (POP-02)
    // ---------------------------------------------------------------------------------------------

    @Test
    void removeMember_shouldThrowForbidden_whenManagerIsNotProjectManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.of(member(MANAGER.userId(), "sato kenji", "佐藤 健司", false)));

        assertForbidden(() -> projectService.removeMember(PROJECT_ID, 2L));
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void removeMember_shouldSoftDeleteMember_whenValid() {
        givenProjectManagerOf(project());
        ProjectMember target = member(2L, "suzuki haruka", "鈴木 春香", false);
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 2L))).thenReturn(Optional.of(target));

        RemoveProjectMemberResponse result = projectService.removeMember(PROJECT_ID, 2L);

        assertThat(result.getProjectId()).isEqualTo(PROJECT_ID);
        assertThat(result.getUserId()).isEqualTo(2L);
        assertThat(target.getDeletedAt()).isNotNull();
        verify(projectMemberRepository).save(target);
    }

    @Test
    void removeMember_shouldThrowForbidden_whenStaff() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);

        assertThatThrownBy(() -> projectService.removeMember(PROJECT_ID, 3L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.FORBIDDEN_ACCESS));
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void removeMember_shouldThrowNotFound_whenProjectMissing() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.removeMember(999L, 2L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void removeMember_shouldThrowValidationError_whenRemovingSelf() {
        givenProjectManagerOf(project());

        assertValidationError(() -> projectService.removeMember(PROJECT_ID, MANAGER.userId()));
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void removeMember_shouldThrowValidationError_whenTargetIsProjectManager() {
        givenProjectManagerOf(project());
        ProjectMember manager = member(3L, "takahashi aoi", "高橋 葵", true);
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 3L))).thenReturn(Optional.of(manager));

        assertValidationError(() -> projectService.removeMember(PROJECT_ID, 3L));
        assertThat(manager.getDeletedAt()).isNull();
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void removeMember_shouldThrowNotFound_whenNotMember() {
        givenProjectManagerOf(project());
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 4L))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.removeMember(PROJECT_ID, 4L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void removeMember_shouldThrowNotFound_whenAlreadySoftDeleted() {
        givenProjectManagerOf(project());
        ProjectMember removed = member(4L, "alex mckenzie", "アレキサンダー・マッケンジー", false);
        removed.setDeletedAt(LocalDateTime.of(2026, 11, 1, 9, 0));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, 4L))).thenReturn(Optional.of(removed));

        assertThatThrownBy(() -> projectService.removeMember(PROJECT_ID, 4L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(projectMemberRepository, never()).save(any());
    }

    // ---------------------------------------------------------------------------------------------
    // API-14: createProject (POP-04)
    // ---------------------------------------------------------------------------------------------

    @Test
    void createProject_shouldThrowForbidden_whenStaff() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);

        assertThatThrownBy(() -> projectService.createProject(createRequest("新規案件", "PRJ-100")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void createProject_shouldTrimAndSaveActiveProject_andAddCreatorAsManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.existsByProjectCode("PRJ-100")).thenReturn(false);
        when(projectRepository.saveAndFlush(any(Project.class))).thenAnswer(invocation -> {
            Project toSave = invocation.getArgument(0);
            toSave.setProjectId(100L);
            return toSave;
        });

        CreateProjectResponse result =
                projectService.createProject(createRequest("  新規案件  ", "  PRJ-100 "));

        assertThat(result.getProjectId()).isEqualTo(100L);
        assertThat(result.getProjectName()).isEqualTo("新規案件");
        assertThat(result.getProjectCode()).isEqualTo("PRJ-100");
        assertThat(result.isActive()).isTrue();

        ArgumentCaptor<Project> projectCaptor = ArgumentCaptor.forClass(Project.class);
        verify(projectRepository).saveAndFlush(projectCaptor.capture());
        assertThat(projectCaptor.getValue().getIsActive()).isTrue();

        List<ProjectMember> members = captureCreatedMembers();
        assertThat(members).hasSize(1);
        assertThat(members.get(0).getId()).isEqualTo(new ProjectMemberId(100L, MANAGER.userId()));
        assertThat(members.get(0).getIsManager()).isTrue();
    }

    @Test
    void createProject_shouldThrowDuplicate_whenProjectCodeExists() {
        // existsByProjectCode không lọc deleted_at -> bao gồm cả dự án active lẫn đã xóa mềm.
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.existsByProjectCode("PRJ-001")).thenReturn(true);

        assertDuplicateProjectCode(() -> projectService.createProject(createRequest("新規案件", "PRJ-001")));
        verify(projectRepository, never()).saveAndFlush(any());
        verify(projectMemberRepository, never()).saveAll(anyList());
    }

    @Test
    void createProject_shouldThrowDuplicate_whenConcurrentInsertViolatesUniqueCode() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.existsByProjectCode("PRJ-100")).thenReturn(false);
        when(projectRepository.saveAndFlush(any(Project.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        assertDuplicateProjectCode(() -> projectService.createProject(createRequest("新規案件", "PRJ-100")));
        verify(projectMemberRepository, never()).saveAll(anyList());
    }

    @Test
    void createProject_shouldThrowValidationError_whenNameOrCodeBlankAfterTrim() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);

        assertValidationError(() -> projectService.createProject(createRequest("   ", "PRJ-100")));
        assertValidationError(() -> projectService.createProject(createRequest("新規案件", "  ")));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void createProject_shouldThrowValidationError_whenTooLongAfterTrim() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);

        assertValidationError(() -> projectService.createProject(
                createRequest("あ".repeat(CreateProjectRequest.PROJECT_NAME_MAX_LENGTH + 1), "PRJ-100")));
        assertValidationError(() -> projectService.createProject(
                createRequest("新規案件", "C".repeat(CreateProjectRequest.PROJECT_CODE_MAX_LENGTH + 1))));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void createProject_shouldThrowValidationError_whenMemberIdsDuplicated() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        CreateProjectRequest request = createRequest("新規案件", "PRJ-100");
        request.setMemberIds(List.of(4L, 4L));

        assertValidationError(() -> projectService.createProject(request));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void createProject_shouldThrowNotFound_whenMemberMissingOrSoftDeleted() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(userRepository.findByUserIdAndDeletedAtIsNull(77L)).thenReturn(Optional.empty());
        CreateProjectRequest request = createRequest("新規案件", "PRJ-100");
        request.setMemberIds(List.of(77L));

        assertThatThrownBy(() -> projectService.createProject(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with userId : '77'");
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void createProject_shouldAddMembersAsNonManager_andSkipCreatorInMemberIds() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(userRepository.findByUserIdAndDeletedAtIsNull(MANAGER.userId()))
                .thenReturn(Optional.of(user(MANAGER.userId())));
        when(userRepository.findByUserIdAndDeletedAtIsNull(4L)).thenReturn(Optional.of(user(4L)));
        when(projectRepository.existsByProjectCode("PRJ-100")).thenReturn(false);
        when(projectRepository.saveAndFlush(any(Project.class))).thenAnswer(invocation -> {
            Project toSave = invocation.getArgument(0);
            toSave.setProjectId(100L);
            return toSave;
        });
        CreateProjectRequest request = createRequest("新規案件", "PRJ-100");
        request.setMemberIds(List.of(MANAGER.userId(), 4L));

        projectService.createProject(request);

        List<ProjectMember> members = captureCreatedMembers();
        assertThat(members).hasSize(2);
        assertThat(members.get(0).getId()).isEqualTo(new ProjectMemberId(100L, MANAGER.userId()));
        assertThat(members.get(0).getIsManager()).isTrue();
        assertThat(members.get(1).getId()).isEqualTo(new ProjectMemberId(100L, 4L));
        assertThat(members.get(1).getIsManager()).isFalse();
    }

    // ---------------------------------------------------------------------------------------------
    // API-13: canManageProject / canEditProjectCode
    // ---------------------------------------------------------------------------------------------

    @Test
    void getProjectDetail_shouldAllowManageAndCodeEdit_whenProjectManagerAndNoWorkLogs() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(1L, "sato kenji", "佐藤 健司", true)));
        when(dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(false);

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.isCanManageProject()).isTrue();
        assertThat(result.isCanAddMember()).isTrue();
        assertThat(result.isCanEditProjectCode()).isTrue();
    }

    @Test
    void getProjectDetail_shouldLockCodeEdit_whenProjectHasWorkLogs() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(1L, "sato kenji", "佐藤 健司", true)));
        when(dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(true);

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.isCanManageProject()).isTrue();
        assertThat(result.isCanEditProjectCode()).isFalse();
    }

    @Test
    void getProjectDetail_shouldNotAllowManage_whenManagerIsOnlyNormalMember() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(1L, "sato kenji", "佐藤 健司", false),
                member(3L, "takahashi aoi", "高橋 葵", true)));

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.isCanAddMember()).isFalse();
        assertThat(result.isCanManageProject()).isFalse();
        assertThat(result.isCanEditProjectCode()).isFalse();
        verify(dailyLogDetailRepository, never()).existsByProject_ProjectIdAndDeletedAtIsNull(anyLong());
    }

    @Test
    void getProjectDetail_shouldNotAllowManage_whenStaffEvenIfProjectManagerFlag() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.existsByIdProjectIdAndIdUserIdAndDeletedAtIsNull(PROJECT_ID, 2L))
                .thenReturn(true);
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(2L, "suzuki haruka", "鈴木 春香", true)));

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.isCanManageProject()).isFalse();
        assertThat(result.isCanEditProjectCode()).isFalse();
    }

    @Test
    void getProjectDetail_shouldLockCodeEdit_whenProjectClosed() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        Project closed = project();
        closed.setIsActive(false);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(closed));
        when(projectMemberRepository.findActiveMembersWithUser(PROJECT_ID)).thenReturn(List.of(
                member(1L, "sato kenji", "佐藤 健司", true)));

        ProjectDetailResponse result = projectService.getProjectDetail(PROJECT_ID);

        assertThat(result.isCanManageProject()).isTrue();
        assertThat(result.isCanEditProjectCode()).isFalse();
        verify(dailyLogDetailRepository, never()).existsByProject_ProjectIdAndDeletedAtIsNull(anyLong());
    }

    // ---------------------------------------------------------------------------------------------
    // API-18: updateProject (POP-04 chế độ sửa)
    // ---------------------------------------------------------------------------------------------

    @Test
    void updateProject_shouldTrimAndUpdateName_whenCodeUnchanged_evenIfWorkLogsExist() {
        Project target = givenProjectManagerOf(project());
        when(projectRepository.saveAndFlush(target)).thenReturn(target);

        CreateProjectResponse result = projectService.updateProject(
                PROJECT_ID, updateRequest("  Hệ thống HR v2  ", " PRJ-001 "));

        assertThat(result.getProjectName()).isEqualTo("Hệ thống HR v2");
        assertThat(result.getProjectCode()).isEqualTo("PRJ-001");
        assertThat(result.isActive()).isTrue();
        // Mã không đổi -> không cần kiểm tra giờ công / trùng mã.
        verify(dailyLogDetailRepository, never()).existsByProject_ProjectIdAndDeletedAtIsNull(anyLong());
        verify(projectRepository, never()).existsByProjectCodeAndProjectIdNot(any(), anyLong());
    }

    @Test
    void updateProject_shouldChangeCode_whenNoWorkLogsAndNotDuplicated() {
        Project target = givenProjectManagerOf(project());
        when(dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(false);
        when(projectRepository.existsByProjectCodeAndProjectIdNot("PRJ-099", PROJECT_ID)).thenReturn(false);
        when(projectRepository.saveAndFlush(target)).thenReturn(target);

        CreateProjectResponse result =
                projectService.updateProject(PROJECT_ID, updateRequest("Hệ thống HR", "PRJ-099"));

        assertThat(result.getProjectCode()).isEqualTo("PRJ-099");
        assertThat(target.getProjectCode()).isEqualTo("PRJ-099");
    }

    @Test
    void updateProject_shouldTreatCaseOnlyChangeAsCodeChange() {
        givenProjectManagerOf(project());
        when(dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(true);

        assertValidationError(() -> projectService.updateProject(
                PROJECT_ID, updateRequest("Hệ thống HR", "prj-001")));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateProject_shouldThrowValidationError_whenChangingCodeAfterWorkLogs() {
        givenProjectManagerOf(project());
        when(dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(true);

        assertThatThrownBy(() -> projectService.updateProject(
                PROJECT_ID, updateRequest("Hệ thống HR", "PRJ-099")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                    assertThat(businessEx.getDetails()).isInstanceOf(java.util.Map.class);
                    assertThat(((java.util.Map<?, ?>) businessEx.getDetails()).containsKey("projectCode")).isTrue();
                });
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateProject_shouldThrowDuplicate_whenNewCodeUsedByOtherProject() {
        givenProjectManagerOf(project());
        when(dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(false);
        when(projectRepository.existsByProjectCodeAndProjectIdNot("PRJ-002", PROJECT_ID)).thenReturn(true);

        assertDuplicateProjectCode(() -> projectService.updateProject(
                PROJECT_ID, updateRequest("Hệ thống HR", "PRJ-002")));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateProject_shouldThrowDuplicate_whenConcurrentUpdateViolatesUniqueCode() {
        givenProjectManagerOf(project());
        when(dailyLogDetailRepository.existsByProject_ProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(false);
        when(projectRepository.existsByProjectCodeAndProjectIdNot("PRJ-099", PROJECT_ID)).thenReturn(false);
        when(projectRepository.saveAndFlush(any(Project.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        assertDuplicateProjectCode(() -> projectService.updateProject(
                PROJECT_ID, updateRequest("Hệ thống HR", "PRJ-099")));
    }

    @Test
    void updateProject_shouldThrowValidationError_whenProjectClosed() {
        Project closed = project();
        closed.setIsActive(false);
        givenProjectManagerOf(closed);

        assertValidationError(() -> projectService.updateProject(
                PROJECT_ID, updateRequest("Hệ thống HR v2", "PRJ-001")));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateProject_shouldThrowValidationError_whenNameOrCodeBlankOrTooLong() {
        givenProjectManagerOf(project());

        assertValidationError(() -> projectService.updateProject(PROJECT_ID, updateRequest("  ", "PRJ-001")));
        assertValidationError(() -> projectService.updateProject(PROJECT_ID, updateRequest("Hệ thống HR", " ")));
        assertValidationError(() -> projectService.updateProject(PROJECT_ID, updateRequest(
                "あ".repeat(CreateProjectRequest.PROJECT_NAME_MAX_LENGTH + 1), "PRJ-001")));
        assertValidationError(() -> projectService.updateProject(PROJECT_ID, updateRequest(
                "Hệ thống HR", "C".repeat(CreateProjectRequest.PROJECT_CODE_MAX_LENGTH + 1))));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateProject_shouldThrowForbidden_whenStaff() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);

        assertForbidden(() -> projectService.updateProject(PROJECT_ID, updateRequest("X", "PRJ-001")));
        verify(projectRepository, never()).findByProjectIdAndDeletedAtIsNull(anyLong());
    }

    @Test
    void updateProject_shouldThrowForbidden_whenManagerIsNotProjectManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.of(member(MANAGER.userId(), "sato kenji", "佐藤 健司", false)));

        assertForbidden(() -> projectService.updateProject(PROJECT_ID, updateRequest("X", "PRJ-001")));
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateProject_shouldThrowForbidden_whenProjectManagerWasRemoved() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        ProjectMember removed = member(MANAGER.userId(), "sato kenji", "佐藤 健司", true);
        removed.setDeletedAt(LocalDateTime.of(2026, 11, 1, 9, 0));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.of(removed));

        assertForbidden(() -> projectService.updateProject(PROJECT_ID, updateRequest("X", "PRJ-001")));
    }

    @Test
    void updateProject_shouldThrowNotFound_whenProjectMissingOrSoftDeleted() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.updateProject(999L, updateRequest("X", "PRJ-001")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------------------------------------------------------------------------------------
    // API-19: updateProjectStatus (POP-02)
    // ---------------------------------------------------------------------------------------------

    @Test
    void updateProjectStatus_shouldCloseActiveProject() {
        Project target = givenProjectManagerOf(project());
        when(projectRepository.save(target)).thenReturn(target);

        CreateProjectResponse result = projectService.updateProjectStatus(PROJECT_ID, statusRequest(false));

        assertThat(result.isActive()).isFalse();
        assertThat(target.getIsActive()).isFalse();
    }

    @Test
    void updateProjectStatus_shouldReopenClosedProject() {
        Project closed = project();
        closed.setIsActive(false);
        Project target = givenProjectManagerOf(closed);
        when(projectRepository.save(target)).thenReturn(target);

        CreateProjectResponse result = projectService.updateProjectStatus(PROJECT_ID, statusRequest(true));

        assertThat(result.isActive()).isTrue();
        assertThat(target.getIsActive()).isTrue();
    }

    @Test
    void updateProjectStatus_shouldThrowValidationError_whenStatusUnchanged() {
        givenProjectManagerOf(project());
        assertValidationError(() -> projectService.updateProjectStatus(PROJECT_ID, statusRequest(true)));

        Project closed = project();
        closed.setIsActive(false);
        givenProjectManagerOf(closed);
        assertValidationError(() -> projectService.updateProjectStatus(PROJECT_ID, statusRequest(false)));

        verify(projectRepository, never()).save(any());
    }

    @Test
    void updateProjectStatus_shouldThrowForbidden_whenStaffOrNotProjectManager() {
        when(currentUserProvider.getCurrentUser()).thenReturn(STAFF);
        assertForbidden(() -> projectService.updateProjectStatus(PROJECT_ID, statusRequest(false)));

        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(project()));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.empty());
        assertForbidden(() -> projectService.updateProjectStatus(PROJECT_ID, statusRequest(false)));

        verify(projectRepository, never()).save(any());
    }

    @Test
    void updateProjectStatus_shouldThrowNotFound_whenProjectMissingOrSoftDeleted() {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.updateProjectStatus(999L, statusRequest(false)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /** MANAGER đăng nhập là manager active của dự án `target`. */
    private Project givenProjectManagerOf(Project target) {
        when(currentUserProvider.getCurrentUser()).thenReturn(MANAGER);
        when(projectRepository.findByProjectIdAndDeletedAtIsNull(PROJECT_ID)).thenReturn(Optional.of(target));
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, MANAGER.userId())))
                .thenReturn(Optional.of(member(MANAGER.userId(), "sato kenji", "佐藤 健司", true)));
        return target;
    }

    private UpdateProjectRequest updateRequest(String projectName, String projectCode) {
        return UpdateProjectRequest.builder()
                .projectName(projectName)
                .projectCode(projectCode)
                .build();
    }

    private UpdateProjectStatusRequest statusRequest(boolean isActive) {
        return UpdateProjectStatusRequest.builder().isActive(isActive).build();
    }

    private void assertForbidden(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_ACCESS);
                });
    }

    private CreateProjectRequest createRequest(String projectName, String projectCode) {
        return CreateProjectRequest.builder()
                .projectName(projectName)
                .projectCode(projectCode)
                .build();
    }

    @SuppressWarnings("unchecked")
    private List<ProjectMember> captureCreatedMembers() {
        ArgumentCaptor<List<ProjectMember>> captor = ArgumentCaptor.forClass(List.class);
        verify(projectMemberRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private void assertDuplicateProjectCode(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE_PROJECT_CODE);
                });
    }

    @SuppressWarnings("unchecked")
    private List<ProjectMember> captureSaved() {
        ArgumentCaptor<List<ProjectMember>> captor = ArgumentCaptor.forClass(List.class);
        verify(projectMemberRepository).saveAllAndFlush(captor.capture());
        return captor.getValue();
    }

    private AddProjectMembersRequest addRequest(Long... userIds) {
        return AddProjectMembersRequest.builder()
                .members(java.util.Arrays.stream(userIds)
                        .map(id -> AddProjectMembersRequest.MemberItem.builder()
                                .userId(id)
                                .isManager(false)
                                .build())
                        .toList())
                .build();
    }

    private User user(Long userId) {
        return User.builder()
                .userId(userId)
                .userName("user" + userId)
                .fullname("社員 " + userId)
                .departmentId(1)
                .role("staff")
                .build();
    }

    private void assertValidationError(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException businessEx = (BusinessException) ex;
                    assertThat(businessEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(businessEx.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });
    }

    private Project project() {
        return Project.builder()
                .projectId(PROJECT_ID)
                .projectCode("PRJ-001")
                .projectName("Hệ thống HR")
                .isActive(true)
                .build();
    }

    private ProjectMember member(Long userId, String userName, String fullname, boolean isManager) {
        Department department = Department.builder()
                .departmentId(1)
                .departmentCode("DEV")
                .departmentName("開発部")
                .build();
        User user = User.builder()
                .userId(userId)
                .userName(userName)
                .fullname(fullname)
                .departmentId(1)
                .department(department)
                .role(isManager ? "manager" : "staff")
                .build();
        return ProjectMember.builder()
                .id(new ProjectMemberId(PROJECT_ID, userId))
                .isManager(isManager)
                .user(user)
                .build();
    }
}
