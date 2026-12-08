<#-- Modified from Keycloak 26.8.2, theme/base/login/login.ftl, Apache-2.0. See ../NOTICE.md. -->
<#import "template.ftl" as layout>
<#import "passkeys.ftl" as passkeys>
<@layout.registrationLayout displayMessage=!messagesPerField.existsError('username','password') displayInfo=realm.password; section>
    <#if section = "header">
        ${msg("loginAccountTitle")}
    <#elseif section = "form">
        <#if realm.password>
            <form id="kc-form-login" class="kc-form" onsubmit="login.disabled = true; return true;" action="${url.loginAction}" method="post">
                <#if !usernameHidden??>
                    <div class="kc-field">
                        <label for="username" class="field-label"><#if !realm.loginWithEmailAllowed>${msg("username")}<#elseif !realm.registrationEmailAsUsername>${msg("usernameOrEmail")}<#else>${msg("email")}</#if></label>
                        <input id="username" class="input" name="username" value="${(login.username!'')}" type="text"
                               autofocus autocomplete="${(enableWebAuthnConditionalUI?has_content)?then('username webauthn', 'username')}"
                               <#if messagesPerField.existsError('username','password')>aria-invalid="true" aria-describedby="input-error"</#if>
                               dir="ltr">
                        <#if messagesPerField.existsError('username','password')>
                            <span id="input-error" class="field-error" aria-live="polite">
                                ${kcSanitize(messagesPerField.getFirstError('username','password'))?no_esc}
                            </span>
                        </#if>
                    </div>
                </#if>

                <div class="kc-field">
                    <div class="kc-label-row">
                        <label for="password" class="field-label">${msg("password")}</label>
                        <#if realm.resetPasswordAllowed>
                            <a class="kc-small-link" href="${url.loginResetCredentialsUrl}">${msg("doForgotPassword")}</a>
                        </#if>
                    </div>
                    <div class="kc-input-group" dir="ltr">
                        <input id="password" class="input" name="password" type="password" autocomplete="current-password"
                               <#if messagesPerField.existsError('username','password')>aria-invalid="true"</#if>>
                        <button class="btn btn-ghost btn-icon kc-reveal" type="button" aria-label="${msg("showPassword")}"
                                aria-controls="password" data-password-toggle
                                data-icon-show="icon icon-eye" data-icon-hide="icon icon-eye-off"
                                data-label-show="${msg('showPassword')}" data-label-hide="${msg('hidePassword')}">
                            <i class="icon icon-eye" aria-hidden="true"></i>
                        </button>
                    </div>
                    <#if usernameHidden?? && messagesPerField.existsError('username','password')>
                        <span id="input-error" class="field-error" aria-live="polite">
                            ${kcSanitize(messagesPerField.getFirstError('username','password'))?no_esc}
                        </span>
                    </#if>
                </div>

                <#if realm.rememberMe && !usernameHidden??>
                    <label class="kc-check">
                        <input id="rememberMe" name="rememberMe" type="checkbox" <#if login.rememberMe??>checked</#if>>
                        ${msg("rememberMe")}
                    </label>
                </#if>

                <input type="hidden" id="id-hidden-input" name="credentialId" <#if auth.selectedCredential?has_content>value="${auth.selectedCredential}"</#if>>
                <button class="btn btn-primary btn-block" name="login" id="kc-login" type="submit">${msg("doLogIn")}</button>
            </form>
        </#if>
        <@passkeys.conditionalUIData />
        <script type="module" src="${url.resourcesPath}/js/passwordVisibility.js"></script>
    <#elseif section = "info">
        <#if realm.registrationAllowed && !registrationDisabled??>
            <p id="kc-registration">${msg("noAccount")} <a href="${url.registrationUrl}">${msg("doRegister")}</a></p>
        <#else>
            <p id="kc-registration-closed">
                ${msg("registrationClosed")} ${msg("tryDemoFrom")} <a href="/">${msg("homePage")}</a>${msg("noAccountNeeded")}
            </p>
        </#if>
    <#elseif section = "socialProviders">
        <#if realm.password && social?? && social.providers?has_content>
            <div id="kc-social-providers" class="kc-social">
                <p class="kc-divider"><span>${msg("identity-provider-login-label")}</span></p>
                <ul class="kc-social-list">
                    <#list social.providers as p>
                        <li>
                            <a data-once-link data-disabled-class="kc-disabled" id="social-${p.alias}"
                               class="btn btn-secondary btn-block" href="${p.loginUrl}">${p.displayName!}</a>
                        </li>
                    </#list>
                </ul>
            </div>
        </#if>
    </#if>
</@layout.registrationLayout>
