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

package com.tencent.bk.job.file_gateway.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.tencent.bk.audit.annotations.ActionAuditRecord;
import com.tencent.bk.audit.annotations.AuditInstanceRecord;
import com.tencent.bk.audit.context.ActionAuditContext;
import com.tencent.bk.job.common.audit.JobAuditAttributeNames;
import com.tencent.bk.job.common.audit.constants.EventContentConstants;
import com.tencent.bk.job.common.constant.ErrorCode;
import com.tencent.bk.job.common.exception.AlreadyExistsException;
import com.tencent.bk.job.common.exception.FailedPreconditionException;
import com.tencent.bk.job.common.exception.NotFoundException;
import com.tencent.bk.job.common.iam.constant.ActionId;
import com.tencent.bk.job.common.iam.constant.ResourceTypeId;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.common.mysql.JobTransactional;
import com.tencent.bk.job.common.util.json.JsonUtils;
import com.tencent.bk.job.file_gateway.auth.FileSourceAuthService;
import com.tencent.bk.job.file_gateway.dao.filesource.CurrentTenantFileSourceDAO;
import com.tencent.bk.job.file_gateway.dao.filesource.FileSourceTypeDAO;
import com.tencent.bk.job.file_gateway.dao.filesource.FileWorkerDAO;
import com.tencent.bk.job.file_gateway.model.dto.FileSourceBasicInfoDTO;
import com.tencent.bk.job.file_gateway.model.dto.FileSourceDTO;
import com.tencent.bk.job.file_gateway.model.dto.FileSourceTypeDTO;
import com.tencent.bk.job.file_gateway.model.dto.FileWorkerDTO;
import com.tencent.bk.job.file_gateway.model.req.common.FileSourceMetaData;
import com.tencent.bk.job.file_gateway.model.req.common.FileSourceStaticParam;
import com.tencent.bk.job.file_gateway.model.req.common.FileWorkerConfig;
import com.tencent.bk.job.file_gateway.service.FileSourceService;
import com.tencent.bk.job.file_gateway.service.validation.FileSourceValidateService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
public class FileSourceServiceImpl implements FileSourceService {

    private final FileSourceTypeDAO fileSourceTypeDAO;
    private final CurrentTenantFileSourceDAO currentTenantFileSourceDAO;
    private final FileWorkerDAO fileWorkerDAO;
    private final FileSourceAuthService fileSourceAuthService;
    private final FileSourceValidateService fileSourceValidateService;

    @Autowired
    public FileSourceServiceImpl(FileSourceTypeDAO fileSourceTypeDAO,
                                 CurrentTenantFileSourceDAO currentTenantFileSourceDAO,
                                 FileWorkerDAO fileWorkerDAO,
                                 FileSourceAuthService fileSourceAuthService,
                                 FileSourceValidateService fileSourceValidateService) {
        this.fileSourceTypeDAO = fileSourceTypeDAO;
        this.currentTenantFileSourceDAO = currentTenantFileSourceDAO;
        this.fileWorkerDAO = fileWorkerDAO;
        this.fileSourceAuthService = fileSourceAuthService;
        this.fileSourceValidateService = fileSourceValidateService;
    }

    @Override
    public List<FileSourceTypeDTO> listUniqueFileSourceType(String storageType) {
        List<FileSourceTypeDTO> fileSourceTypeDTOList = fileSourceTypeDAO.listEnabledTypeOrderByVersion(storageType);
        Set<String> codeSet = new HashSet<>();
        List<FileSourceTypeDTO> resultList = new ArrayList<>();
        // 多个Worker提供的同一种文件源能力只取版本最高的任意一个作为标准
        for (FileSourceTypeDTO fileSourceTypeDTO : fileSourceTypeDTOList) {
            if (!codeSet.contains(fileSourceTypeDTO.getCode())) {
                resultList.add(fileSourceTypeDTO);
                codeSet.add(fileSourceTypeDTO.getCode());
            }
        }
        return resultList;
    }

    @Override
    public List<Long> listFileSourceOwnerAppIds(Long appId, String credentialId, String alias) {
        return currentTenantFileSourceDAO.listFileSourceOwnerAppIds(appId, credentialId, alias);
    }

    @Override
    public Integer countAvailableFileSource(Long appId, String credentialId, String alias,
                                            Collection<Long> ownerAppIds) {
        return currentTenantFileSourceDAO.countAvailableLikeFileSource(appId, credentialId, alias, ownerAppIds);
    }

    @Override
    public Integer countWorkTableFileSource(Long appId, String credentialId, String alias) {
        return currentTenantFileSourceDAO.countWorkTableFileSource(appId, credentialId, alias);
    }

    @Override
    public Integer countWorkTableFileSource(List<Long> appIdList, List<Integer> idList) {
        return currentTenantFileSourceDAO.countWorkTableFileSource(appIdList, idList);
    }

    @Override
    public List<FileSourceDTO> listAvailableFileSource(Long appId, String credentialId, String alias, Integer start,
                                                       Integer pageSize,
                                                       Collection<Long> ownerAppIds) {
        return currentTenantFileSourceDAO.listAvailableFileSource(appId, credentialId, alias, start, pageSize,
                                                                  ownerAppIds);
    }

    @Override
    public List<FileSourceDTO> listWorkTableFileSource(Long appId, String credentialId, String alias, Integer start,
                                                       Integer pageSize) {
        return currentTenantFileSourceDAO.listWorkTableFileSource(appId, credentialId, alias, start, pageSize);
    }

    @Override
    public List<FileSourceDTO> listWorkTableFileSource(List<Long> appIdList, List<Integer> idList, Integer start,
                                                       Integer pageSize) {
        return currentTenantFileSourceDAO.listWorkTableFileSource(appIdList, idList, start, pageSize);
    }

    @Override
    @ActionAuditRecord(
        actionId = ActionId.CREATE_FILE_SOURCE,
        instance = @AuditInstanceRecord(
            resourceType = ResourceTypeId.FILE_SOURCE,
            instanceIds = "#$?.id",
            instanceNames = "#fileSource?.alias"
        ),
        content = EventContentConstants.CREATE_FILE_SOURCE
    )
    @JobTransactional(
        transactionManager = "jobFileGatewayTransactionManager",
        rollbackFor = {Exception.class, Error.class}
    )
    public FileSourceDTO saveFileSource(User user, Long appId, FileSourceDTO fileSource) {
        authCreate(user, appId);
        authUseTicketIfNeeded(user, appId, fileSource.getCredentialId());
        checkFileSourceSecurity(fileSource);
        normalizeShareScope(fileSource);

        if (existsCode(appId, fileSource.getCode())) {
            throw new FailedPreconditionException(
                ErrorCode.FILE_SOURCE_CODE_ALREADY_EXISTS,
                new String[]{fileSource.getCode()}
            );
        }

        if (currentTenantFileSourceDAO.checkFileSourceExists(fileSource.getAppId(), fileSource.getAlias())) {
            throw new AlreadyExistsException(ErrorCode.FILE_SOURCE_ALIAS_ALREADY_EXISTS,
                new String[]{fileSource.getAlias()});
        }

        Integer id = currentTenantFileSourceDAO.insertFileSource(fileSource);
        fileSource.setId(id);

        boolean registerResult = fileSourceAuthService.registerFileSource(
            user, fileSource.getId(), fileSource.getAlias());
        if (!registerResult) {
            log.warn("Fail to register file_source to iam:({},{})", fileSource.getId(), fileSource.getAlias());
        }
        return getFileSourceById(id);
    }

    /**
     * Web/ESB 入口均要求传入类型编码，fileSourceType 为空说明编码未匹配到已知类型，按不支持的类型拒绝
     */
    private void checkFileSourceSecurity(FileSourceDTO fileSource) {
        fileSourceValidateService.checkFilePrefix(fileSource.getFilePrefix());
        FileSourceTypeDTO fileSourceType = fileSource.getFileSourceType();
        String fileSourceTypeCode = fileSourceType == null ? null : fileSourceType.getCode();
        fileSourceValidateService.checkFileSource(fileSourceTypeCode, fileSource.getFileSourceInfoMap());
    }

    /**
     * 归一化文件源的共享范围：非公共文件源不允许带任何共享范围。
     * 前端「设为公共存储 → 全业务 → 取消公共存储」等操作可能提交
     * publicFlag = false + shareToAllApp = true 的矛盾数据，落库后会被其他业务读到。
     * 放在 service 层这个共同漏斗上，Web 与 ESB 入口一并覆盖。
     */
    private void normalizeShareScope(FileSourceDTO fileSource) {
        if (Boolean.TRUE.equals(fileSource.getPublicFlag())) {
            return;
        }
        if (Boolean.TRUE.equals(fileSource.getShareToAllApp())
            || CollectionUtils.isNotEmpty(fileSource.getSharedAppIdList())) {
            log.info("Reset share scope of non-public file source, appId={}, code={}",
                fileSource.getAppId(), fileSource.getCode());
        }
        fileSource.setShareToAllApp(false);
        fileSource.setSharedAppIdList(new ArrayList<>());
    }

    private void authView(User user, long appId, int fileSourceId) {
        fileSourceAuthService.authViewFileSource(user, new AppResourceScope(appId), fileSourceId, null)
            .denyIfNoPermission();
    }

    private void authCreate(User user, long appId) {
        fileSourceAuthService.authCreateFileSource(user, new AppResourceScope(appId)).denyIfNoPermission();
    }

    private void authManage(User user, long appId, int fileSourceId) {
        fileSourceAuthService.authManageFileSource(user, new AppResourceScope(appId),
            fileSourceId, null).denyIfNoPermission();
    }

    /**
     * 文件源绑定凭据时校验 USE_TICKET 权限。
     *
     * <p>当 credentialId 非空时执行校验；为空表示该文件源未绑定凭据，按原行为放行。
     * 更新场景下不论新旧 credentialId 是否变更，只要绑定了非空凭据就需要校验，
     * 防止 IAM 权限在生命周期中被回收后仍可继续使用。</p>
     */
    private void authUseTicketIfNeeded(User user, long appId, String credentialId) {
        if (StringUtils.isBlank(credentialId)) {
            return;
        }
        fileSourceAuthService.authUseTicket(user, new AppResourceScope(appId), credentialId)
            .denyIfNoPermission();
    }

    @Override
    @ActionAuditRecord(
        actionId = ActionId.MANAGE_FILE_SOURCE,
        instance = @AuditInstanceRecord(
            resourceType = ResourceTypeId.FILE_SOURCE,
            instanceIds = "#fileSource?.id",
            instanceNames = "$?.alias"
        ),
        content = EventContentConstants.EDIT_FILE_SOURCE
    )
    public FileSourceDTO updateFileSourceById(User user, Long appId, FileSourceDTO fileSource) {
        authManage(user, appId, fileSource.getId());
        authUseTicketIfNeeded(user, appId, fileSource.getCredentialId());
        checkFileSourceSecurity(fileSource);
        normalizeShareScope(fileSource);

        if (existsCodeExceptId(appId, fileSource.getCode(), fileSource.getId())) {
            throw new FailedPreconditionException(
                ErrorCode.FILE_SOURCE_CODE_ALREADY_EXISTS,
                new String[]{fileSource.getCode()}
            );
        }

        FileSourceDTO originFileSource = getFileSourceById(appId, fileSource.getId());
        fileSource.setAppId(appId);
        int affectedNum = currentTenantFileSourceDAO.updateFileSource(fileSource);
        if (affectedNum != 1) {
            throw new NotFoundException(ErrorCode.FILE_SOURCE_NOT_EXIST);
        }
        log.info(
            "updateFileSourceById, username={}, appId={}, fileSourceId={}, affectedNum={}",
            user.getUsername(),
            appId,
            fileSource.getId(),
            affectedNum
        );

        FileSourceDTO updateFileSource = getFileSourceById(appId, fileSource.getId());

        // 审计
        ActionAuditContext.current()
            .setOriginInstance(FileSourceDTO.toEsbFileSourceV3DTO(originFileSource))
            .setInstance(FileSourceDTO.toEsbFileSourceV3DTO(updateFileSource));

        return updateFileSource;
    }

    @Override
    public FileSourceTypeDTO getFileSourceTypeByCode(String code) {
        return fileSourceTypeDAO.getByCode(code);
    }

    @Override
    @ActionAuditRecord(
        actionId = ActionId.MANAGE_FILE_SOURCE,
        instance = @AuditInstanceRecord(
            resourceType = ResourceTypeId.FILE_SOURCE,
            instanceIds = "#id"
        ),
        content = EventContentConstants.DELETE_FILE_SOURCE
    )
    public Integer deleteFileSourceById(User user, Long appId, Integer id) {
        authManage(user, appId, id);

        FileSourceDTO fileSource = getFileSourceById(appId, id);
        ActionAuditContext.current().setInstanceName(fileSource.getAlias());

        return currentTenantFileSourceDAO.deleteFileSourceById(appId, id);
    }

    @Override
    @ActionAuditRecord(
        actionId = ActionId.MANAGE_FILE_SOURCE,
        instance = @AuditInstanceRecord(
            resourceType = ResourceTypeId.FILE_SOURCE,
            instanceIds = "#id"
        ),
        content = EventContentConstants.SWITCH_FILE_SOURCE_STATUS
    )
    public Boolean enableFileSourceById(User user, Long appId, Integer id, Boolean enableFlag) {
        authManage(user, appId, id);
        FileSourceDTO fileSource = getFileSourceById(id);
        if (fileSource == null) {
            throw new NotFoundException(ErrorCode.FILE_SOURCE_NOT_EXIST);
        }

        // 审计
        ActionAuditContext.current()
            .setInstanceName(fileSource.getAlias())
            .addAttribute(JobAuditAttributeNames.OPERATION, enableFlag ? "Switch on" : "Switch off");

        return currentTenantFileSourceDAO.enableFileSourceById(user.getUsername(), appId, id, enableFlag) == 1;
    }

    @Override
    @ActionAuditRecord(
        actionId = ActionId.VIEW_FILE_SOURCE,
        instance = @AuditInstanceRecord(
            resourceType = ResourceTypeId.FILE_SOURCE,
            instanceIds = "#id",
            instanceNames = "#$?.alias"
        ),
        content = EventContentConstants.VIEW_FILE_SOURCE
    )
    public FileSourceDTO getFileSourceById(User user, Long appId, Integer id) {
        authView(user, appId, id);
        return getVisibleFileSourceById(appId, id);
    }

    @Override
    public FileSourceDTO getVisibleFileSourceById(Long appId, Integer id) {
        FileSourceDTO source = getFileSourceById(id);
        if (source == null || (!appId.equals(source.getAppId()) && !isSharedWithApp(source, appId))) {
            throw new NotFoundException(ErrorCode.FILE_SOURCE_NOT_EXIST);
        }
        return source;
    }

    private boolean isSharedWithApp(FileSourceDTO source, Long appId) {
        return Boolean.TRUE.equals(source.getEnable()) && Boolean.TRUE.equals(source.getPublicFlag())
            && (Boolean.TRUE.equals(source.getShareToAllApp())
                || CollectionUtils.emptyIfNull(source.getSharedAppIdList()).contains(appId));
    }

    @Override
    public FileSourceDTO getFileSourceById(Long appId, Integer id) {
        FileSourceDTO source = getFileSourceById(id);
        if (source == null || appId == null || !appId.equals(source.getAppId())) {
            throw new NotFoundException(ErrorCode.FILE_SOURCE_NOT_EXIST);
        }
        return source;
    }

    @Override
    public FileSourceDTO getFileSourceById(Integer id) {
        return currentTenantFileSourceDAO.getFileSourceById(id);
    }

    @Override
    public List<FileSourceBasicInfoDTO> listFileSourceByIds(Collection<Integer> ids) {
        return currentTenantFileSourceDAO.listFileSourceByIds(ids);
    }

    @Override
    public FileSourceDTO getFileSourceByCode(Long appId, String code) {
        return currentTenantFileSourceDAO.getFileSourceByCode(appId, code);
    }

    private Long chooseAvailableWorker(String fileSourceTypeCode) {
        List<FileSourceTypeDTO> fileSourceTypeDTOList =
            fileSourceTypeDAO.listByCodeOrderByVersion(fileSourceTypeCode);
        // 多Worker同文件源标准选择策略：取版本最新的一个
        return fileSourceTypeDTOList.get(0).getWorkerId();
    }

    @Override
    public List<FileSourceStaticParam> getFileSourceParams(Long appId, String fileSourceTypeCode) {
        // 根据文件源类型选中一个Worker
        Long workerId = chooseAvailableWorker(fileSourceTypeCode);
        // 拿到Worker的配置，解析其定义的文件源Params
        FileWorkerDTO fileWorkerDTO = fileWorkerDAO.getFileWorkerById(workerId);
        FileWorkerConfig fileWorkerConfig = JsonUtils.fromJson(fileWorkerDTO.getConfigStr(),
            new TypeReference<FileWorkerConfig>() {
            });
        List<FileSourceMetaData> fileSourceMetaDataList = fileWorkerConfig.getFileSourceMetaDataList();
        for (FileSourceMetaData fileSourceMetaData : fileSourceMetaDataList) {
            if (StringUtils.isNotBlank(fileSourceTypeCode)
                && fileSourceTypeCode.equals(fileSourceMetaData.getFileSourceTypeCode())) {
                return fileSourceMetaData.getStaticParamList();
            }
        }
        return null;
    }

    @Override
    public Boolean checkFileSourceAlias(Long appId, String alias, Integer fileSourceId) {
        int count = currentTenantFileSourceDAO.countFileSourceInApp(appId, null, alias);
        if (count == 0) {
            return true;
        } else {
            if (fileSourceId != null && fileSourceId > 0) {
                // 修改时Alias不变的情况
                FileSourceDTO fileSourceDTO = getFileSourceById(fileSourceId);
                return fileSourceDTO != null && fileSourceDTO.getAlias().equals(alias);
            }
        }
        return false;
    }

    @Override
    public boolean existsCode(Long appId, String code) {
        return currentTenantFileSourceDAO.existsCode(appId, code);
    }

    @Override
    public boolean existsCodeExceptId(Long appId, String code, Integer exceptId) {
        return currentTenantFileSourceDAO.existsCodeExceptId(appId, code, exceptId);
    }

    @Override
    public boolean existsFileSource(Long appId, Integer id) {
        return currentTenantFileSourceDAO.existsFileSource(appId, id);
    }

    @Override
    public Integer getFileSourceIdByCode(Long appId, String code) {
        return currentTenantFileSourceDAO.getFileSourceIdByCode(appId, code);
    }
}
