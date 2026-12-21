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

import com.tencent.bk.job.common.constant.AccountCategoryEnum;
import com.tencent.bk.job.common.context.JobContextThreadLocal;
import com.tencent.bk.job.common.exception.InvalidParamException;
import com.tencent.bk.job.common.exception.NotFoundException;
import com.tencent.bk.job.common.iam.model.AuthResult;
import com.tencent.bk.job.common.model.User;
import com.tencent.bk.job.common.model.dto.AppResourceScope;
import com.tencent.bk.job.common.paas.user.UserLocalCache;
import com.tencent.bk.job.common.service.AppScopeMappingService;
import com.tencent.bk.job.common.tenant.TenantService;
import com.tencent.bk.job.common.util.JobContextUtil;
import com.tencent.bk.job.common.util.json.JsonUtils;
import com.tencent.bk.job.manage.api.common.constants.OSTypeEnum;
import com.tencent.bk.job.manage.api.common.constants.account.AccountTypeEnum;
import com.tencent.bk.job.manage.api.common.constants.globalsetting.GlobalSettingKeys;
import com.tencent.bk.job.manage.api.inner.impl.ServiceAccountResourceImpl;
import com.tencent.bk.job.manage.api.web.impl.WebAppAccountResourceImpl;
import com.tencent.bk.job.manage.auth.AccountAuthService;
import com.tencent.bk.job.manage.dao.globalsetting.GlobalSettingDAO;
import com.tencent.bk.job.manage.model.dto.GlobalSettingDTO;
import com.tencent.bk.job.manage.model.web.request.AccountCreateUpdateReq;
import com.tencent.bk.job.manage.model.web.request.globalsetting.AccountNameRule;
import com.tencent.bk.job.manage.service.globalsetting.impl.GlobalSettingsServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountNameRuleTest {
    private static final long APP_ID = 100L;
    private static final String TENANT_ID = "tenant-b";
    private static final String RULE_KEY = GlobalSettingKeys.KEY_CURRENT_NAME_RULES;

    @Mock
    private GlobalSettingDAO globalSettingDAO;
    @Mock
    private TenantService tenantService;
    @Mock
    private AccountAuthService accountAuthService;
    @Mock
    private AppScopeMappingService appScopeMappingService;
    @Mock
    private UserLocalCache userLocalCache;
    @InjectMocks
    private GlobalSettingsServiceImpl globalSettingsService;

    private AccountServiceImpl accountService;
    private ServiceAccountResourceImpl serviceResource;
    private final AppResourceScope scope = new AppResourceScope(APP_ID);
    private final User user = new User(TENANT_ID, "admin", "admin");

    @BeforeEach
    void setUp() {
        JobContextUtil.setUserLang("zh_CN");
        accountService = new AccountServiceImpl(null, null, globalSettingsService, accountAuthService, null, null);
        serviceResource = new ServiceAccountResourceImpl(accountService, accountAuthService, appScopeMappingService,
            userLocalCache, tenantService);
    }

    @AfterEach
    void tearDown() {
        JobContextThreadLocal.unset();
    }

    @Test
    @DisplayName("页面创建账号时按当前业务租户的命名规则校验")
    void createFromWeb() {
        JobContextUtil.setUser(user);
        setRule(RULE_KEY);
        WebAppAccountResourceImpl resource = new WebAppAccountResourceImpl(accountService, accountAuthService, null);
        assertThatThrownBy(() -> resource.saveAccount("admin", scope, "biz", "100", request("root")))
            .isInstanceOf(InvalidParamException.class);
        assertThat(accountService.checkCreateParam(TENANT_ID, request("bk_root"), true, true)).isTrue();
    }

    @Test
    @DisplayName("作业导入使用目标业务租户的英文规则，不使用调用方租户的规则")
    void importIntoTargetTenant() {
        JobContextUtil.setUser(new User("default", "admin", "admin"));
        JobContextUtil.setUserLang("en");
        setRule(GlobalSettingKeys.KEY_CURRENT_NAME_RULES_EN);
        when(tenantService.getTenantIdByAppId(APP_ID)).thenReturn(TENANT_ID);
        when(appScopeMappingService.getAppResourceScope(APP_ID, null, null)).thenReturn(scope);
        when(userLocalCache.getUser(TENANT_ID, "admin")).thenReturn(user);
        when(accountAuthService.authCreateAccount(user, scope)).thenReturn(AuthResult.pass(user));
        assertThatThrownBy(() -> serviceResource.saveAccount("admin", APP_ID, request("root")))
            .isInstanceOf(InvalidParamException.class);
    }

    @Test
    @DisplayName("内部创建账号时无需依赖请求中的租户信息")
    void saveOrGetAccountWithoutUserContext() {
        setRule(RULE_KEY);
        when(tenantService.getTenantIdByAppId(APP_ID)).thenReturn(TENANT_ID);
        assertThatThrownBy(() -> serviceResource.saveOrGetAccount("admin", null, null, null, APP_ID, request("root")))
            .isInstanceOf(InvalidParamException.class);
    }

    @Test
    @DisplayName("业务租户未配置命名规则时保持原有行为")
    void noRuleConfigured() {
        assertThat(accountService.checkCreateParam(TENANT_ID, request("root"), true, true)).isTrue();
        verify(globalSettingDAO).getGlobalSetting(RULE_KEY, TENANT_ID);
    }

    @Test
    @DisplayName("未找到业务所属租户时不查询默认租户的规则")
    void missingTenant() {
        assertThatThrownBy(() -> serviceResource.saveOrGetAccount("admin", null, null, null, APP_ID, request("root")))
            .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(globalSettingDAO);
    }

    private void setRule(String key) {
        AccountNameRule rule = new AccountNameRule(OSTypeEnum.LINUX, "bk_.*", "以 bk_ 开头");
        when(globalSettingDAO.getGlobalSetting(key, TENANT_ID))
            .thenReturn(new GlobalSettingDTO(key, JsonUtils.toJson(List.of(rule)), null, TENANT_ID));
    }

    private AccountCreateUpdateReq request(String account) {
        AccountCreateUpdateReq req = new AccountCreateUpdateReq();
        req.setCategory(AccountCategoryEnum.SYSTEM.getValue());
        req.setType(AccountTypeEnum.LINUX.getType());
        req.setAlias("linux");
        req.setAccount(account);
        return req;
    }
}
