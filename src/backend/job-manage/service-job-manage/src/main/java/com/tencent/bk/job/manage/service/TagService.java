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

package com.tencent.bk.job.manage.service;

import com.tencent.bk.job.common.constant.JobResourceTypeEnum;
import com.tencent.bk.job.common.model.BaseSearchCondition;
import com.tencent.bk.job.common.model.PageData;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.manage.model.dto.ResourceTagDTO;
import com.tencent.bk.job.manage.model.dto.TagDTO;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @since 30/9/2019 16:48
 */
public interface TagService {
    /**
     * 根据 Tag ID 查询 Tag 信息
     *
     * @param tagId Tag ID
     * @return TagDTO Tag 信息
     */
    TagDTO getTagInfoById(Long tagId);

    /**
     * 根据 Tag IDs 批量查询 Tag 信息
     *
     * @param tagIds Tag IDs
     * @return Tag列表
     */
    List<TagDTO> listTagInfoByIds(Collection<Long> tagIds);

    /**
     * 根据业务 ID 和 Tag ID 查询 Tag 信息
     *
     * @param appId 业务 ID
     * @param tagId Tag ID
     * @return TagDTO Tag 信息
     */
    TagDTO getTagInfoById(Long appId, Long tagId);

    /**
     * 根据业务 ID 查询所有 Tag
     *
     * @param appId 业务 ID
     * @return Tag 信息列表
     */
    List<TagDTO> listTagsByAppId(Long appId);

    /**
     * 根据业务ID和tagIdList批量查询标签
     *
     * @param appId     业务ID
     * @param tagIdList 标签ID列表
     * @return 标签列表
     */
    List<TagDTO> listTagsByAppIdAndTagIdList(Long appId, List<Long> tagIdList);

    /**
     * 新增 Tag
     *
     * @param user 操作人
     * @param tag  Tag
     * @return Tag
     */
    TagDTO createTag(User user, TagDTO tag);

    /**
     * 更新 Tag 信息
     *
     * @param user 操作人
     * @param tag  Tag
     * @return 是否成功
     */
    boolean updateTagById(User user, TagDTO tag);

    /**
     * 批量创建不存在的标签
     */
    List<TagDTO> createNewTagIfNotExist(List<TagDTO> tags, Long appId, String username);

    /**
     * 标签通用查询
     *
     * @param appId          业务ID
     * @param tagNameKeyword 标签名称
     * @return
     */
    List<TagDTO> listTags(Long appId, String tagNameKeyword);

    /**
     * 分页查询标签列表
     *
     * @param tagQuery            查询条件
     * @param baseSearchCondition 基础查询条件
     * @return 分页的标签列表
     */
    PageData<TagDTO> listPageTags(TagDTO tagQuery, BaseSearchCondition baseSearchCondition);

    /**
     * 删除标签
     *
     * @param user  用户账号
     * @param appId 业务 ID
     * @param tagId 标签ID
     */
    void deleteTag(User user, long appId, Long tagId);

    /**
     * 查询业务标签或公共标签的引用，供统计使用。
     */
    List<ResourceTagDTO> listResourceTagsByTagId(Long appId, Long tagId);

    /**
     * 批量更新关联前，按当前业务严格校验来源标签。
     */
    List<ResourceTagDTO> listResourceTagsForUpdate(long appId, Long tagId);

    List<ResourceTagDTO> listResourcesTagsByTagIdAndResourceType(Long appId, Long tagId, Integer resourceType);

    List<ResourceTagDTO> listResourceTagsByResourceTypeAndResourceIds(Long appId,
                                                                      Integer resourceType,
                                                                      List<String> resourceIds);

    List<ResourceTagDTO> listResourceTagsByTagIds(Long appId, List<Long> tagIds);

    boolean batchDeleteResourceTags(Long appId, Integer resourceType, String resourceId, List<Long> tagIds);

    boolean batchDeleteResourceTags(Long appId, Integer resourceType, String resourceId);

    boolean batchSaveResourceTags(List<ResourceTagDTO> resourceTags);

    void batchPatchResourceTags(User user, long appId, Map<JobResourceTypeEnum, Set<String>> resourceGroups,
                                List<Long> addTagIds, List<Long> deleteTagIds);

    void patchResourceTags(Integer resourceType, String resourceId, List<Long> latestTagIds);

    Map<Long, Long> countResourcesByTag(List<ResourceTagDTO> tags);

    List<String> listAppTaggedResourceIds(Long appId, Integer resourceType);

    List<String> listResourceIdsWithAllTagIds(Integer resourceType, List<Long> tagIds);

    /**
     * 检查标签名称
     *
     * @param appId 业务ID
     * @param tagId 标签ID
     * @param name  标签名称
     * @return 是否合法
     */
    boolean checkTagName(Long appId, Long tagId, String name);

    List<TagDTO> listAllTags();
}
