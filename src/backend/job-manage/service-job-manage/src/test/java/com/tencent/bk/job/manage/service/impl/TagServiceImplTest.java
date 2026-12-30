/*
 * Tencent is pleased to support the open source community by making BK-JOB蓝鲸智云作业平台 available.
 *
 * Copyright (C) 2021 Tencent.  All rights reserved.
 *
 * BK-JOB蓝鲸智云作业平台 is licensed under the MIT License.
 *
 * License for BK-JOB蓝鲸智云作业平台:
 * --------------------------------------------------------------------
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
 * documentation files (the "Software"), to deal in the Software without restriction, including without limitation
 * the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and
 * to permit persons to whom the Software is furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or substantial portions of
 * the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO
 * THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF
 * CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS
 * IN THE SOFTWARE.
 */

package com.tencent.bk.job.manage.service.impl;

import com.tencent.bk.job.common.constant.ErrorCode;
import com.tencent.bk.job.common.constant.JobResourceTypeEnum;
import com.tencent.bk.job.common.exception.InvalidParamException;
import com.tencent.bk.job.common.exception.NotFoundException;
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.manage.auth.TagAuthService;
import com.tencent.bk.job.manage.dao.ResourceTagDAO;
import com.tencent.bk.job.manage.dao.ScriptDAO;
import com.tencent.bk.job.manage.dao.TagDAO;
import com.tencent.bk.job.manage.dao.template.TaskTemplateDAO;
import com.tencent.bk.job.manage.model.dto.ResourceTagDTO;
import com.tencent.bk.job.manage.model.dto.TagDTO;
import com.tencent.bk.job.manage.model.dto.task.TaskTemplateInfoDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.tencent.bk.job.common.constant.JobConstants.PUBLIC_APP_ID;
import static com.tencent.bk.job.common.constant.JobResourceTypeEnum.APP_SCRIPT;
import static com.tencent.bk.job.common.constant.JobResourceTypeEnum.PUBLIC_SCRIPT;
import static com.tencent.bk.job.common.constant.JobResourceTypeEnum.TEMPLATE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@DisplayName("TagServiceImpl 标签归属与资源关联测试")
class TagServiceImplTest {

    private static final String TENANT_ID = "tenant-a";
    private static final long APP_ID = 1L;
    private static final long OTHER_APP_ID = 2L;
    private static final long TAG_ID = 10L;
    private static final long PUBLIC_TAG_ID = 30L;

    private TagDAO tagDAO;
    private ResourceTagDAO resourceTagDAO;
    private ScriptDAO scriptDAO;
    private TaskTemplateDAO templateDAO;
    private TagServiceImpl tagService;
    private User user;

    @BeforeEach
    void setUp() {
        tagDAO = mock(TagDAO.class);
        resourceTagDAO = mock(ResourceTagDAO.class);
        scriptDAO = mock(ScriptDAO.class);
        templateDAO = mock(TaskTemplateDAO.class);
        TagAuthService authService = mock(TagAuthService.class);
        user = new User(TENANT_ID, "tester", "tester");
        when(authService.authManageTag(eq(user), any(), anyLong(), isNull())).thenReturn(AuthResult.pass(user));
        tagService = new TagServiceImpl(tagDAO, resourceTagDAO, authService, scriptDAO, templateDAO);
    }

    @Test
    @DisplayName("删除当前业务的标签后清理资源关联")
    void deleteTagAndLinks() {
        when(tagDAO.getTagById(APP_ID, TAG_ID)).thenReturn(buildTag(APP_ID, TAG_ID));
        when(tagDAO.deleteTagById(APP_ID, TAG_ID)).thenReturn(true);

        tagService.deleteTag(user, APP_ID, TAG_ID);

        InOrder order = inOrder(tagDAO, resourceTagDAO);
        order.verify(tagDAO).deleteTagById(APP_ID, TAG_ID);
        order.verify(resourceTagDAO).deleteResourceTags(TAG_ID);
    }

    @Test
    @DisplayName("当前业务下查不到标签时不删除标签及关联")
    void rejectForeignTagDeletion() {
        assertThatThrownBy(() -> tagService.deleteTag(user, APP_ID, PUBLIC_TAG_ID))
            .isInstanceOf(NotFoundException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.ILLEGAL_PARAM_WITH_PARAM_NAME);

        verify(tagDAO).getTagById(APP_ID, PUBLIC_TAG_ID);
        verify(tagDAO, never()).deleteTagById(anyLong(), anyLong());
        verifyNoInteractions(resourceTagDAO);
    }

    @Test
    @DisplayName("标签删除未命中时不清理资源关联")
    void keepLinksOnDeleteMiss() {
        when(tagDAO.getTagById(APP_ID, TAG_ID)).thenReturn(buildTag(APP_ID, TAG_ID));
        when(tagDAO.deleteTagById(APP_ID, TAG_ID)).thenReturn(false);

        assertThatThrownBy(() -> tagService.deleteTag(user, APP_ID, TAG_ID))
            .isInstanceOf(NotFoundException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.ILLEGAL_PARAM_WITH_PARAM_NAME);
        verify(tagDAO).deleteTagById(APP_ID, TAG_ID);
        verifyNoInteractions(resourceTagDAO);
    }

    @Test
    @DisplayName("业务标签可用于引用统计和批量更新")
    void readAndUpdateAppTag() {
        TagDTO tag = buildTag(APP_ID, TAG_ID);
        ResourceTagDTO ref = new ResourceTagDTO(APP_SCRIPT.getValue(), "script", TAG_ID);
        when(tagDAO.getTagById(TAG_ID)).thenReturn(tag);
        when(tagDAO.getTagById(APP_ID, TAG_ID)).thenReturn(tag);
        when(resourceTagDAO.listResourceTags(TAG_ID)).thenReturn(List.of(ref));

        assertThat(tagService.listResourceTagsByTagId(APP_ID, TAG_ID))
            .extracting(ResourceTagDTO::getTag).containsExactly(tag);
        assertThat(tagService.listResourceTagsForUpdate(APP_ID, TAG_ID)).containsExactly(ref);
        verify(tagDAO).getTagById(APP_ID, TAG_ID);
    }

    @Test
    @DisplayName("同一公共标签可参与业务引用统计，但不能作为业务批量更新的来源")
    void publicTagIsReadOnlyInApp() {
        TagDTO tag = buildTag(PUBLIC_APP_ID, PUBLIC_TAG_ID);
        ResourceTagDTO ref = new ResourceTagDTO(PUBLIC_SCRIPT.getValue(), "shared", PUBLIC_TAG_ID);
        when(tagDAO.getTagById(PUBLIC_TAG_ID)).thenReturn(tag);
        when(tagDAO.getTagById(APP_ID, PUBLIC_TAG_ID)).thenReturn(null);
        when(resourceTagDAO.listResourceTags(PUBLIC_TAG_ID)).thenReturn(List.of(ref));

        assertThat(tagService.listResourceTagsByTagId(APP_ID, PUBLIC_TAG_ID))
            .extracting(ResourceTagDTO::getTag).containsExactly(tag);
        assertThatThrownBy(() -> tagService.listResourceTagsForUpdate(APP_ID, PUBLIC_TAG_ID))
            .isInstanceOf(NotFoundException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.ILLEGAL_PARAM_WITH_PARAM_NAME);
        verify(tagDAO).getTagById(APP_ID, PUBLIC_TAG_ID);
        verify(resourceTagDAO).listResourceTags(PUBLIC_TAG_ID);
    }

    @ParameterizedTest
    @ValueSource(longs = {TAG_ID, 99L})
    @DisplayName("引用统计拒绝其他业务和不存在的标签")
    void rejectInvalidTagForStats(long tagId) {
        when(tagDAO.getTagById(TAG_ID)).thenReturn(buildTag(OTHER_APP_ID, TAG_ID));

        assertThatThrownBy(() -> tagService.listResourceTagsByTagId(APP_ID, tagId))
            .isInstanceOf(NotFoundException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.ILLEGAL_PARAM_WITH_PARAM_NAME);
        verifyNoInteractions(resourceTagDAO);
    }

    @Test
    @DisplayName("脚本和模板同时调整标签时各写入一次完整的新增和移除列表")
    void tagScriptsAndTemplates() {
        long newTagId = 11L;
        when(tagDAO.listTagsByIds(eq(APP_ID), anyList()))
            .thenReturn(List.of(buildTag(APP_ID, TAG_ID), buildTag(APP_ID, newTagId)));
        when(scriptDAO.listScriptIdsInScope(TENANT_ID, APP_ID, Set.of("script"))).thenReturn(List.of("script"));
        when(templateDAO.listTaskTemplateBasicInfoByIds(List.of(42L))).thenReturn(List.of(buildTemplate(APP_ID)));

        tagService.batchPatchResourceTags(user, APP_ID, Map.of(APP_SCRIPT, Set.of("script"), TEMPLATE, Set.of("42")),
            List.of(newTagId), List.of(TAG_ID));

        ArgumentCaptor<List<ResourceTagDTO>> added = ArgumentCaptor.captor();
        ArgumentCaptor<List<ResourceTagDTO>> removed = ArgumentCaptor.captor();
        verify(resourceTagDAO).batchSaveResourceTags(added.capture());
        verify(resourceTagDAO).deleteResourceTags(removed.capture());
        assertThat(added.getValue()).extracting("resourceType", "resourceId", "tagId")
            .containsExactlyInAnyOrder(tuple(APP_SCRIPT.getValue(), "script", newTagId),
                tuple(TEMPLATE.getValue(), "42", newTagId));
        assertThat(removed.getValue()).extracting("resourceType", "resourceId", "tagId")
            .containsExactlyInAnyOrder(tuple(APP_SCRIPT.getValue(), "script", TAG_ID),
                tuple(TEMPLATE.getValue(), "42", TAG_ID));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("新增或移除列表含范围外标签时整批拒绝")
    void checkAddedAndRemovedTags(boolean addInvalidTag) {
        when(tagDAO.listTagsByIds(eq(APP_ID), anyList())).thenReturn(List.of(buildTag(APP_ID, TAG_ID)));
        List<Long> add = List.of(addInvalidTag ? PUBLIC_TAG_ID : TAG_ID);
        List<Long> remove = List.of(addInvalidTag ? TAG_ID : PUBLIC_TAG_ID);

        assertThatThrownBy(() -> tagService.batchPatchResourceTags(user, APP_ID,
            Map.of(APP_SCRIPT, Set.of("script")), add, remove))
            .isInstanceOf(InvalidParamException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.ILLEGAL_PARAM_WITH_PARAM_NAME);
        ArgumentCaptor<List<Long>> ids = ArgumentCaptor.captor();
        verify(tagDAO).listTagsByIds(eq(APP_ID), ids.capture());
        assertThat(ids.getValue()).containsExactlyInAnyOrder(TAG_ID, PUBLIC_TAG_ID);
        verifyNoInteractions(resourceTagDAO);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("模板属于其他业务或已不存在时不写入同批脚本关联")
    void rejectInvalidTemplate(boolean exists) {
        when(tagDAO.listTagsByIds(APP_ID, List.of(TAG_ID))).thenReturn(List.of(buildTag(APP_ID, TAG_ID)));
        when(scriptDAO.listScriptIdsInScope(TENANT_ID, APP_ID, Set.of("script"))).thenReturn(List.of("script"));
        when(templateDAO.listTaskTemplateBasicInfoByIds(List.of(42L)))
            .thenReturn(exists ? List.of(buildTemplate(OTHER_APP_ID)) : List.of());

        assertThatThrownBy(() -> tagService.batchPatchResourceTags(user, APP_ID,
            Map.of(APP_SCRIPT, Set.of("script"), TEMPLATE, Set.of("42")), List.of(TAG_ID), null))
            .isInstanceOf(NotFoundException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.TEMPLATE_NOT_EXIST);
        verifyNoInteractions(resourceTagDAO);
    }

    @Test
    @DisplayName("业务脚本部分不在当前范围时不移除任何标签")
    void rejectPartialScriptMatch() {
        Set<String> scripts = Set.of("script", "other");
        when(tagDAO.listTagsByIds(APP_ID, List.of(TAG_ID))).thenReturn(List.of(buildTag(APP_ID, TAG_ID)));
        when(scriptDAO.listScriptIdsInScope(TENANT_ID, APP_ID, scripts)).thenReturn(List.of("script"));

        assertThatThrownBy(() -> tagService.batchPatchResourceTags(user, APP_ID,
            Map.of(APP_SCRIPT, scripts), null, List.of(TAG_ID)))
            .isInstanceOf(NotFoundException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.SCRIPT_NOT_EXIST);
        verify(scriptDAO).listScriptIdsInScope(TENANT_ID, APP_ID, scripts);
        verifyNoInteractions(resourceTagDAO);
    }

    @Test
    @DisplayName("当前租户的公共脚本可以单独添加和移除公共标签")
    void updatePublicScriptTags() {
        Map<JobResourceTypeEnum, Set<String>> groups = Map.of(PUBLIC_SCRIPT, Set.of("shared"));
        when(tagDAO.listTagsByIds(PUBLIC_APP_ID, List.of(PUBLIC_TAG_ID)))
            .thenReturn(List.of(buildTag(PUBLIC_APP_ID, PUBLIC_TAG_ID)));
        when(scriptDAO.listScriptIdsInScope(TENANT_ID, PUBLIC_APP_ID, groups.get(PUBLIC_SCRIPT)))
            .thenReturn(List.of("shared"));

        tagService.batchPatchResourceTags(user, PUBLIC_APP_ID, groups, List.of(PUBLIC_TAG_ID), null);

        ArgumentCaptor<List<ResourceTagDTO>> added = ArgumentCaptor.captor();
        verify(resourceTagDAO).batchSaveResourceTags(added.capture());
        verify(resourceTagDAO, never()).deleteResourceTags(anyList());
        assertThat(added.getValue()).extracting("resourceType", "resourceId", "tagId")
            .containsExactly(tuple(PUBLIC_SCRIPT.getValue(), "shared", PUBLIC_TAG_ID));

        tagService.batchPatchResourceTags(user, PUBLIC_APP_ID, groups, null, List.of(PUBLIC_TAG_ID));

        ArgumentCaptor<List<ResourceTagDTO>> removed = ArgumentCaptor.captor();
        verify(resourceTagDAO).deleteResourceTags(removed.capture());
        assertThat(removed.getValue()).extracting("resourceType", "resourceId", "tagId")
            .containsExactly(tuple(PUBLIC_SCRIPT.getValue(), "shared", PUBLIC_TAG_ID));
        verifyNoMoreInteractions(resourceTagDAO);
    }

    @Test
    @DisplayName("当前租户查不到公共脚本时不写入标签关联")
    void rejectForeignPublicScript() {
        Set<String> scripts = Set.of("foreign");
        when(tagDAO.listTagsByIds(PUBLIC_APP_ID, List.of(PUBLIC_TAG_ID)))
            .thenReturn(List.of(buildTag(PUBLIC_APP_ID, PUBLIC_TAG_ID)));

        assertThatThrownBy(() -> tagService.batchPatchResourceTags(user, PUBLIC_APP_ID,
            Map.of(PUBLIC_SCRIPT, scripts), List.of(PUBLIC_TAG_ID), null))
            .isInstanceOf(NotFoundException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.SCRIPT_NOT_EXIST);
        verify(scriptDAO).listScriptIdsInScope(TENANT_ID, PUBLIC_APP_ID, scripts);
        verifyNoInteractions(resourceTagDAO);
    }

    @Test
    @DisplayName("公共脚本不能使用业务标签")
    void rejectAppTagInPublicScope() {
        assertThatThrownBy(() -> tagService.batchPatchResourceTags(user, PUBLIC_APP_ID,
            Map.of(PUBLIC_SCRIPT, Set.of("shared")), List.of(TAG_ID), null))
            .isInstanceOf(InvalidParamException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.ILLEGAL_PARAM_WITH_PARAM_NAME);
        verify(tagDAO).listTagsByIds(PUBLIC_APP_ID, List.of(TAG_ID));
        verifyNoInteractions(resourceTagDAO);
    }

    private TagDTO buildTag(long appId, long tagId) {
        TagDTO tag = new TagDTO();
        tag.setId(tagId);
        tag.setAppId(appId);
        tag.setName("tag");
        return tag;
    }

    private TaskTemplateInfoDTO buildTemplate(long appId) {
        TaskTemplateInfoDTO template = new TaskTemplateInfoDTO();
        template.setId(42L);
        template.setAppId(appId);
        return template;
    }
}
