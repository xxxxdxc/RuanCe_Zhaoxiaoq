// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.cloud.recaptchaenterprise.v1.RecaptchaEnterpriseServiceClient;
import com.google.cloud.recaptchaenterprise.v1.RecaptchaEnterpriseServiceSettings;
import com.google.recaptchaenterprise.v1.Assessment;
import com.google.recaptchaenterprise.v1.CreateAssessmentRequest;
import com.google.recaptchaenterprise.v1.Event;
import com.google.recaptchaenterprise.v1.ProjectName;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.MailService;
import com.sconnect.rule.engine.api.NotificationCenter;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.NotificationTargetId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.mobile.app.MobileApp;
import com.sconnect.server.common.data.mobile.bundle.MobileAppBundle;
import com.sconnect.server.common.data.notification.NotificationType;
import com.sconnect.server.common.data.notification.info.NotificationInfo;
import com.sconnect.server.common.data.oauth2.PlatformType;
import com.sconnect.server.common.data.permission.GroupPermission;
import com.sconnect.server.common.data.security.Authority;
import com.sconnect.server.common.data.security.UserCredentials;
import com.sconnect.server.common.data.security.model.JwtPair;
import com.sconnect.server.common.data.selfregistration.AbstractCaptchaParams;
import com.sconnect.server.common.data.selfregistration.CaptchaParams;
import com.sconnect.server.common.data.selfregistration.EnterpriseCaptchaParams;
import com.sconnect.server.common.data.selfregistration.MobileRedirectParams;
import com.sconnect.server.common.data.selfregistration.SelfRegistrationParams;
import com.sconnect.server.common.data.selfregistration.SignUpField;
import com.sconnect.server.common.data.selfregistration.SignUpFieldId;
import com.sconnect.server.common.data.selfregistration.V2CaptchaParams;
import com.sconnect.server.common.data.selfregistration.V3CaptchaParams;
import com.sconnect.server.common.data.selfregistration.WebSelfRegistrationParams;
import com.sconnect.server.common.data.signup.SignUpRequest;
import com.sconnect.server.common.data.signup.SignUpResult;
import com.sconnect.server.common.data.wl.WhiteLabeling;
import com.sconnect.server.config.SignUpConfig;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.data.RecaptchaValidationResult;
import com.sconnect.server.exception.DataValidationException;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.security.auth.rest.RestAuthenticationDetails;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.model.UserPrincipal;
import com.sconnect.server.service.security.model.token.JwtTokenFactory;
import com.sconnect.server.service.security.system.SystemSecurityService;
import com.sconnect.server.utils.MiscUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.ADDRESS;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.ADDRESS2;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.CITY;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.COUNTRY;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.EMAIL;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.FIRST_NAME;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.LAST_NAME;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.PASSWORD;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.PHONE;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.STATE;
import static com.sconnect.server.common.data.selfregistration.SignUpFieldId.ZIP;
import static com.sconnect.server.common.data.wl.WhiteLabelingType.SELF_REGISTRATION;

@RestController
@ScCoreComponent
@RequestMapping("/api")
@Slf4j
public class SignUpController extends BaseController {

    private static final String SELF_REGISTRATION_SETTINGS_WAS_NOT_FOUND = "Self registration settings was not found";
    private static final String SELF_REGISTRATION_SETTINGS_IS_NOT_ALLOWED = "Self registration is not allowed";

    private static final String WL_SETTINGS_WAS_NOT_FOUND = "White labeling settings was not found";

    private static final String INVALID_APP_SECRET = "Invalid Application Secret!";

    private static final String MOBILE_APP_BUNDLE_WAS_NOT_FOUND = "Mobile app bundle was not found";

    private RestTemplate restTemplate;

    @Autowired
    private SignUpConfig signUpConfig;

    @Autowired
    private MailService mailService;

    @Autowired
    private NotificationCenter notificationCenter;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenFactory tokenFactory;

    @Autowired
    private SystemSecurityService systemSecurityService;

    @PostConstruct
    public void init() throws Exception {
        restTemplate = new RestTemplate();
    }

    @ApiOperation(value = "User Sign Up (signUp)",
            notes = "Process user sign up request. Creates the Customer and corresponding User based on self Registration parameters for the domain. " +
                    "See [Self Registration Controller](/swagger-ui.html#/self-registration-controller) for more details.  " +
                    "The result is either 'SUCCESS' or 'INACTIVE_USER_EXISTS'. " +
                    "If Success, the user will receive an email with instruction to activate the account. " +
                    "The content of the email is customizable via the mail templates.")
    @PostMapping(value = "/noauth/signup")
    public SignUpResult signUp(
            @Parameter(description = "A JSON value representing the signup request.", required = true)
            @RequestBody SignUpRequest signUpRequest, HttpServletRequest request) throws SconnectException, IOException {
        SelfRegistrationParams selfRegistrationParams;
        TenantId tenantId;
        if (!StringUtils.isEmpty(signUpRequest.getPkgName())) {
            validateAppSecret(signUpRequest);
            MobileAppBundle mobileAppBundle = checkMobileSRSettings(signUpRequest.getPkgName(), signUpRequest.getPlatform());
            selfRegistrationParams = mobileAppBundle.getSelfRegistrationParams();
            tenantId = mobileAppBundle.getTenantId();
        } else {
            WhiteLabeling whiteLabeling = checkWebSRSettings(request.getServerName());
            selfRegistrationParams = JacksonUtil.treeToValue(whiteLabeling.getSettings(), WebSelfRegistrationParams.class);
            tenantId = whiteLabeling.getTenantId();
        }

        //validate self-registration is allowed
        validateSelfRegistrationAllowed(selfRegistrationParams);

        //validate required fields
        validateRequiredFields(signUpRequest, selfRegistrationParams);
        String email = signUpRequest.getFields().get(EMAIL);
        String firstName = signUpRequest.getFields().get(FIRST_NAME);
        String lastName = signUpRequest.getFields().get(LAST_NAME);
        String password = signUpRequest.getFields().get(PASSWORD);

        //Verify recaptcha response
        CaptchaParams captcha = selfRegistrationParams.getCaptcha();
        if (captcha instanceof EnterpriseCaptchaParams captchaParams) {
            validateEnterpriseReCaptcha(signUpRequest, request, captchaParams);
        } else if (captcha instanceof V2CaptchaParams || captcha instanceof V3CaptchaParams) {
            validateReCaptcha(signUpRequest.getRecaptchaResponse(), request.getRemoteAddr(),
                    ((AbstractCaptchaParams) captcha).getSecretKey());
        } else {
            throw new DataValidationException("Error validating captcha: wrong captcha version");
        }

        //Verify email
        DataValidator.validateEmail(email);
        User existingUser = userService.findUserByEmail(tenantId, email);
        if (existingUser != null) {
            UserCredentials credentials = userService.findUserCredentialsByUserId(tenantId, existingUser.getId());
            if (credentials.isEnabled()) {
                throw new DataValidationException("User with email '" + existingUser.getEmail() + "' "
                        + " is already registered!");
            } else {
                return SignUpResult.INACTIVE_USER_EXISTS;
            }
        }

        systemSecurityService.validatePassword(password, null);

        Customer savedCustomer = createCustomer(signUpRequest, selfRegistrationParams, tenantId);
        EntityGroup savedUsersGroup = createCustomerUserGroup(selfRegistrationParams, savedCustomer);

        User savedUser = createUser(signUpRequest, selfRegistrationParams, savedCustomer);
        entityGroupService.addEntityToEntityGroup(tenantId, savedUsersGroup.getId(), savedUser.getId());
        UserCredentials savedUserCredentials = saveUserCredentials(savedUser, signUpRequest);

        try {
            sendEmailVerification(tenantId, request, savedUserCredentials, email, null, signUpRequest.getPkgName(), signUpRequest.getPlatform());
        } catch (SconnectException e) {
            customerService.deleteCustomer(tenantId, savedCustomer.getId());
            throw e;
        }
        sendUserActivityNotification(tenantId, NotificationType.USER_REGISTERED, Optional.ofNullable(firstName).orElse("") + " " + Optional.ofNullable(lastName).orElse(""),
                email, selfRegistrationParams.getNotificationRecipient());

        logEntityActionService.logEntityAction(tenantId, savedCustomer.getId(), savedCustomer, savedCustomer.getId(),
                ActionType.ADDED, null);
        logEntityActionService.logEntityAction(tenantId, savedUser.getId(), savedUser, savedUser.getCustomerId(),
                ActionType.ADDED, null);
        logEntityActionService.logEntityAction(tenantId, savedUser.getId(), savedUser, savedCustomer.getId(),
                ActionType.ADDED_TO_ENTITY_GROUP, null, savedUsersGroup.toString(), savedUsersGroup.getName());

        return SignUpResult.SUCCESS;
    }

    private void sendEmailVerification(TenantId tenantId, HttpServletRequest request, UserCredentials userCredentials,
                                       String targetEmail, String baseUrl, String pkgName, PlatformType platformType) throws SconnectException {
        if (baseUrl == null) {
            baseUrl = MiscUtils.constructBaseUrl(request);
        }
        String activationLink = String.format("%s/api/noauth/activateEmail?emailCode=%s", baseUrl, userCredentials.getActivateToken());
        if (!StringUtils.isEmpty(pkgName)) {
            checkNotNull(platformType);
            activationLink = String.format("%s&pkgName=%s&platform=%s", activationLink, pkgName, platformType);
        }
        try {
            mailService.sendActivationEmail(tenantId, activationLink, userCredentials.getActivationTokenTtl(), targetEmail);
        } catch (Exception e) {
            throw new SconnectException("Temporarily unable to send activation email", SconnectErrorCode.GENERAL);
        }
    }

    private void sendUserActivityNotification(TenantId tenantId, NotificationType notificationType, String userFullName, String userEmail, NotificationTargetId recipient) {
        if (recipient == null) {
            return;
        }
        try {
            NotificationInfo notificationInfo;
            if (notificationType == NotificationType.USER_ACTIVATED) {
                notificationInfo = NotificationInfo.userActivated(userFullName, userEmail);
            } else if (notificationType == NotificationType.USER_REGISTERED) {
                notificationInfo = NotificationInfo.userRegistered(userFullName, userEmail);
            } else {
                return;
            }

            notificationCenter.sendSystemNotification(tenantId, recipient, notificationType, notificationInfo);
        } catch (Exception e) {
            log.error("Failed to send {} notification about user {}", notificationType, userEmail, e);
        }
    }

    @ApiOperation(value = "Resend Activation Email (resendEmailActivation)",
            notes = "Request to resend the activation email for the user. Checks that user was not activated yet.")
    @PostMapping(value = "/noauth/resendEmailActivation")
    public void resendEmailActivation(
            @Parameter(description = "Email of the user.", required = true, example = "john.doe@company.com")
            @RequestParam(value = "email") String email,
            @Parameter(description = "Optional package name of the mobile application.")
            @RequestParam(required = false) String pkgName,
            @Parameter(description = "Platform type", schema = @Schema(allowableValues = {"ANDROID", "IOS"}))
            @RequestParam(required = false) PlatformType platform,
            HttpServletRequest request) throws SconnectException {
        TenantId tenantId;
        if (!StringUtils.isEmpty(pkgName)) {
            MobileAppBundle mobileAppBundle = checkMobileSRSettings(pkgName, platform);
            tenantId = mobileAppBundle.getTenantId();
        } else {
            WhiteLabeling whiteLabeling = checkWebSRSettings(request.getServerName());
            tenantId = whiteLabeling.getTenantId();
        }

        User existingUser = userService.findUserByEmail(TenantId.SYS_TENANT_ID, email);
        if (existingUser != null) {
            UserCredentials credentials = userService.findUserCredentialsByUserId(existingUser.getTenantId(), existingUser.getId());
            if (credentials.isEnabled()) {
                throw new DataValidationException("User with email '" + existingUser.getEmail() + "' "
                        + " is already active!");
            } else {
                credentials = userService.checkUserActivationToken(tenantId, credentials);
                sendEmailVerification(tenantId, request, credentials, email, null, pkgName, platform);
            }
        } else {
            throw new DataValidationException("User with email '" + email + "' "
                    + " is not registered!");
        }
    }

    @ApiOperation(value = "Activate User using code from Email (activateEmail)",
            notes = "Activate the user using code(link) from the activation email. " +
                    "Validates the code an redirects according to the signup flow. " +
                    "Checks that user was not activated yet.")
    @GetMapping(value = "/noauth/activateEmail", params = {"emailCode"})
    public ResponseEntity<String> activateEmail(
            @Parameter(description = "Activation token.", required = true)
            @RequestParam(value = "emailCode") String emailCode,
            @Parameter(description = "Optional package name of the mobile application.")
            @RequestParam(required = false) String pkgName,
            @Parameter(description = "Platform type", schema = @Schema(allowableValues = {"ANDROID", "IOS"}))
            @RequestParam(required = false) PlatformType platform,
            HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        HttpStatus responseStatus;
        UserCredentials userCredentials = userService.findUserCredentialsByActivateToken(TenantId.SYS_TENANT_ID, emailCode);
        if (userCredentials != null) {
            String emailVerifiedURI = null;
            try {
                if (!StringUtils.isEmpty(pkgName)) {
                    MobileAppBundle mobileAppBundle = checkMobileSRSettings(pkgName, platform);
                    MobileRedirectParams redirect = mobileAppBundle.getSelfRegistrationParams().getRedirect();
                    emailVerifiedURI = redirect.getScheme() + "://" + redirect.getHost() + "/signup/emailVerified";
                } else {
                    emailVerifiedURI = "/signup/emailVerified";
                }
                URI location = new URI(emailVerifiedURI + "?emailCode=" + emailCode);
                headers.setLocation(location);
                responseStatus = HttpStatus.PERMANENT_REDIRECT;
            } catch (URISyntaxException | SconnectException e) {
                log.error("Unable to create URI with address [{}]", emailVerifiedURI);
                responseStatus = HttpStatus.BAD_REQUEST;
            }
        } else {
            responseStatus = HttpStatus.CONFLICT;
        }
        return new ResponseEntity<>(headers, responseStatus);
    }

    @ApiOperation(value = "Mobile Login redirect (mobileLogin)",
            notes = "This method generates redirect to the special link that is handled by mobile application. Useful for email verification flow on mobile app.")
    @GetMapping(value = "/noauth/login", params = {"pkgName, platform"})
    public ResponseEntity<String> mobileLogin(
            @Parameter(description = "Mobile app package name. Used to identify the application and build the redirect link.", required = true)
            @RequestParam(value = "pkgName") String pkgName,
            @Parameter(description = "Platform type", schema = @Schema(allowableValues = {"ANDROID", "IOS"}), required = true)
            @RequestParam PlatformType platform) throws SconnectException {
        HttpHeaders headers = new HttpHeaders();
        HttpStatus responseStatus;
        MobileAppBundle mobileAppBundle = checkMobileSRSettings(pkgName, platform);
        MobileRedirectParams redirect = mobileAppBundle.getSelfRegistrationParams().getRedirect();
        String redirectURI = redirect.getScheme() + "://" + redirect.getHost() + "/login";
        try {
            URI location = new URI(redirectURI);
            headers.setLocation(location);
            responseStatus = HttpStatus.PERMANENT_REDIRECT;
        } catch (URISyntaxException e) {
            log.error("Unable to create URI with address [{}]", redirectURI);
            responseStatus = HttpStatus.BAD_REQUEST;
        }
        return new ResponseEntity<>(headers, responseStatus);
    }

    @ApiOperation(value = "Activate and login using code from Email (activateUserByEmailCode)",
            notes = "Activate the user using code(link) from the activation email and return the JWT Token. " +
                    "Sends the notification and email about user activation. " +
                    "Checks that user was not activated yet.")
    @PostMapping(value = "/noauth/activateByEmailCode")
    public JwtPair activateUserByEmailCode(
            @Parameter(description = "Activation token.", required = true)
            @RequestParam(value = "emailCode") String emailCode,
            @Parameter(description = "Optional package name of the mobile application.")
            @RequestParam(required = false) String pkgName,
            @Parameter(description = "Platform type", schema = @Schema(allowableValues = {"ANDROID", "IOS"}))
            @RequestParam(required = false) PlatformType platform,
            HttpServletRequest request) throws SconnectException {
        SelfRegistrationParams selfRegistrationParams;
        TenantId tenantId;
        if (!StringUtils.isEmpty(pkgName)) {
            MobileAppBundle mobileAppBundle = checkMobileSRSettings(pkgName, platform);
            selfRegistrationParams = mobileAppBundle.getSelfRegistrationParams();
            tenantId = mobileAppBundle.getTenantId();
        } else {
            WhiteLabeling whiteLabeling = checkWebSRSettings(request.getServerName());
            selfRegistrationParams = JacksonUtil.treeToValue(whiteLabeling.getSettings(), WebSelfRegistrationParams.class);
            tenantId = whiteLabeling.getTenantId();
        }

        UserCredentials userCredentials = userService.findUserCredentialsByActivateToken(TenantId.SYS_TENANT_ID, emailCode);
        if (userCredentials == null) {
            throw new SconnectException("Invalid email code!", SconnectErrorCode.BAD_REQUEST_PARAMS);
        }
        if (userCredentials.getPassword() == null) {
            throw new SconnectException("Unable to activate user!", SconnectErrorCode.PERMISSION_DENIED);
        }
        String encodedPassword = userCredentials.getPassword();
        UserCredentials credentials = userService.activateUserCredentials(TenantId.SYS_TENANT_ID, emailCode, encodedPassword);
        User user = userService.findUserById(TenantId.SYS_TENANT_ID, credentials.getUserId());
        long acceptedTs = System.currentTimeMillis();
        user.setPrivacyPolicyAccepted(acceptedTs);
        user.setTermsOfUseAccepted(acceptedTs);
        user = userService.saveUser(tenantId, user);
        UserPrincipal principal = new UserPrincipal(UserPrincipal.Type.USER_NAME, user.getEmail());
        SecurityUser securityUser = new SecurityUser(user, credentials.isEnabled(), principal, getMergedUserPermissions(user, false));
        String baseUrl = MiscUtils.constructBaseUrl(request);
        String loginUrl;
        if (!StringUtils.isEmpty(pkgName)) {
            loginUrl = String.format("%s/api/noauth/login?pkgName=%s", baseUrl, pkgName);
        } else {
            loginUrl = String.format("%s/login", baseUrl);
        }
        String email = user.getEmail();

        try {
            mailService.sendAccountActivatedEmail(tenantId, loginUrl, email);
        } catch (Exception e) {
            log.warn("Unable to send account activated email for {}: {}", email, e.getMessage());
        }

        sendUserActivityNotification(tenantId, NotificationType.USER_ACTIVATED, user.getFirstName() + " " + user.getLastName(), email, selfRegistrationParams.getNotificationRecipient());

        systemSecurityService.logLoginAction(user, new RestAuthenticationDetails(request), ActionType.LOGIN, null);
        return tokenFactory.createTokenPair(securityUser);
    }

    @ApiOperation(value = "Check privacy policy (privacyPolicyAccepted)",
            notes = "Checks that current user accepted the privacy policy.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN', 'CUSTOMER_USER')")
    @GetMapping(value = "/signup/privacyPolicyAccepted")
    public @ResponseBody
    Boolean privacyPolicyAccepted() throws SconnectException {
        SecurityUser securityUser = getCurrentUser();
        User user = userService.findUserById(securityUser.getTenantId(), securityUser.getId());
        return user.isPrivacyPolicyAccepted();
    }

    @ApiOperation(value = "Accept privacy policy (acceptPrivacyPolicy)",
            notes = "Accept privacy policy by the current user. " +
                    "Stores the acceptance flag 'privacyPolicyAccepted' and the acceptance time 'privacyPolicyAcceptedTs' (epoch milliseconds) " +
                    "in the user's additional info. Repeated acceptance overwrites the stored time.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN', 'CUSTOMER_USER')")
    @PostMapping(value = "/signup/acceptPrivacyPolicy")
    public JwtPair acceptPrivacyPolicy() throws SconnectException {
        SecurityUser securityUser = getCurrentUser();
        User user = userService.findUserById(securityUser.getTenantId(), securityUser.getId());
        user.setPrivacyPolicyAccepted();
        user = userService.saveUser(securityUser.getTenantId(), user);
        UserPrincipal principal = new UserPrincipal(UserPrincipal.Type.USER_NAME, user.getEmail());
        securityUser = new SecurityUser(user, true, principal, getMergedUserPermissions(user, false));
        return tokenFactory.createTokenPair(securityUser);
    }

    @ApiOperation(value = "Check Terms Of User (termsOfUseAccepted)",
            notes = "Checks that current user accepted the privacy policy.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN', 'CUSTOMER_USER')")
    @GetMapping(value = "/signup/termsOfUseAccepted")
    public @ResponseBody
    Boolean termsOfUseAccepted() throws SconnectException {
        SecurityUser securityUser = getCurrentUser();
        User user = userService.findUserById(securityUser.getTenantId(), securityUser.getId());
        return user.isTermsOfUseAccepted();
    }

    @ApiOperation(value = "Accept Terms of Use (acceptTermsOfUse)",
            notes = "Accept Terms of Use by the current user. " +
                    "Stores the acceptance flag 'termsOfUseAccepted' and the acceptance time 'termsOfUseAcceptedTs' (epoch milliseconds) " +
                    "in the user's additional info. Repeated acceptance overwrites the stored time.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN', 'CUSTOMER_USER')")
    @PostMapping(value = "/signup/acceptTermsOfUse")
    public JwtPair acceptTermsOfUse() throws SconnectException {
        SecurityUser securityUser = getCurrentUser();
        User user = userService.findUserById(securityUser.getTenantId(), securityUser.getId());
        user.setTermsOfUseAccepted();
        user = userService.saveUser(securityUser.getTenantId(), user);
        UserPrincipal principal = new UserPrincipal(UserPrincipal.Type.USER_NAME, user.getEmail());
        securityUser = new SecurityUser(user, true, principal, getMergedUserPermissions(user, false));
        return tokenFactory.createTokenPair(securityUser);
    }

    private void validateReCaptcha(String userResponse, String ipAddress, String recaptchaSecretKey) throws SconnectException {
        checkParameter("Recaptcha response", userResponse);
        MultiValueMap<String, Object> parameters = new LinkedMultiValueMap<>();
        parameters.add("secret", recaptchaSecretKey);
        parameters.add("response", userResponse);
        parameters.add("remoteip", ipAddress);

        log.debug("Validating reCAPTCHA:\n    verification url: {}\n    verification parameters: {}", signUpConfig.getRecaptchaVerificationUrl(), parameters);

        try {
            RecaptchaValidationResult result = restTemplate.postForEntity(signUpConfig.getRecaptchaVerificationUrl(), parameters, RecaptchaValidationResult.class).getBody();
            log.debug("reCAPTCHA validation finished: {}", result);
            if (result.isFailure()) {
                log.error("reCAPTCHA validation failed: {}", result);
                throw new DataValidationException("Invalid reCaptcha response!");
            }
        } catch (RestClientException ex) {
            log.error("Error validating reCAPTCHA. User response: [{}], verification URL: [{}]", userResponse, signUpConfig.getRecaptchaVerificationUrl());
            throw new SconnectException("Error validating reCAPTCHA", ex, SconnectErrorCode.GENERAL);
        }
    }

    private void validateEnterpriseReCaptcha(SignUpRequest signUpRequest, HttpServletRequest request, EnterpriseCaptchaParams captchaParams)
            throws IOException {
        try (RecaptchaEnterpriseServiceClient client = RecaptchaEnterpriseServiceClient.create(
                RecaptchaEnterpriseServiceSettings.newBuilder()
                        .setCredentialsProvider(FixedCredentialsProvider.create(
                                ServiceAccountCredentials.fromStream(new ByteArrayInputStream(captchaParams.getServiceAccountCredentials().getBytes()))))
                        .build())) {
            String siteKey;
            if (signUpRequest.getPlatform() == PlatformType.ANDROID) {
                siteKey = captchaParams.getAndroidKey();
            } else if (signUpRequest.getPlatform() == PlatformType.IOS) {
                siteKey = captchaParams.getIosKey();
            } else {
                log.error("Error validating reCAPTCHA. Wrong platform type: [{}]", signUpRequest.getPlatform());
                throw new DataValidationException("Error validating reCAPTCHA: platform could not be detected");
            }
            Event event = Event.newBuilder()
                    .setSiteKey(siteKey)
                    .setToken(signUpRequest.getRecaptchaResponse())
                    .setUserIpAddress(request.getRemoteAddr())
                    .setUserAgent(request.getHeader("User-Agent"))
                    .build();

            CreateAssessmentRequest createAssessmentRequest =
                    CreateAssessmentRequest.newBuilder()
                            .setParent(ProjectName.of(captchaParams.getProjectId()).toString())
                            .setAssessment(Assessment.newBuilder().setEvent(event).build())
                            .build();

            Assessment response = client.createAssessment(createAssessmentRequest);

            if (!response.getTokenProperties().getValid()) {
                log.error("Error validating reCAPTCHA. Invalid reCaptcha response: [{}] ", response.getTokenProperties());
                throw new DataValidationException("Error validating reCAPTCHA: Invalid reCaptcha response");
            }
            if (!response.getTokenProperties().getAction().equals(captchaParams.getLogActionName())) {
                log.error("Error validating reCAPTCHA. Wrong recaptcha action name: [{}]", response.getTokenProperties().getAction());
                throw new DataValidationException("Error validating reCAPTCHA: recaptcha action name");
            }
            float recaptchaScore = response.getRiskAnalysis().getScore();
            if (recaptchaScore < 0.95) {
                log.error("Error validating reCAPTCHA. Low score: [{}]", recaptchaScore);
                throw new DataValidationException("Error validating reCAPTCHA: score is low");
            }
        }
    }

    private void validateRequiredFields(SignUpRequest signUpRequest, SelfRegistrationParams selfRegistrationParams) throws SconnectException {
        Map<SignUpFieldId, String> signUpRequestFields = signUpRequest.getFields();
        List<SignUpField> selfRegisterSignUpFields = selfRegistrationParams.getSignUpFields();
        if (selfRegisterSignUpFields != null) {
            for (SignUpField field : selfRegisterSignUpFields) {
                if (field.isRequired() && field.getId().isValidate()) {
                    checkNotNull(signUpRequestFields.get(field.getId()));
                }
            }
        } else {
            checkNotNull(signUpRequestFields.get(EMAIL));
            checkNotNull(signUpRequestFields.get(PASSWORD));
            checkNotNull(signUpRequestFields.get(FIRST_NAME));
            checkNotNull(signUpRequestFields.get(LAST_NAME));
        }
    }

    private EntityGroup createCustomerUserGroup(SelfRegistrationParams selfRegistrationParams, Customer savedCustomer) {
        TenantId tenantId = savedCustomer.getTenantId();
        EntityGroup usersEntityGroup = entityGroupService.findOrCreateUserGroup(tenantId, savedCustomer.getId(), "Self Registration Users",
                "Autogenerated Self Registration group");

        List<GroupPermission> permissions = selfRegistrationParams.getPermissions();
        for (GroupPermission permission : permissions) {
            permission.setTenantId(tenantId);
            permission.setUserGroupId(usersEntityGroup.getId());
            if (permission.getEntityGroupId() != null) {
                EntityGroup entityGroup = entityGroupService.findEntityGroupById(tenantId, permission.getEntityGroupId());
                if (entityGroup != null) {
                    permission.setEntityGroupType(entityGroup.getType());
                    groupPermissionService.saveGroupPermission(tenantId, permission);
                }
            } else {
                groupPermissionService.saveGroupPermission(tenantId, permission);
            }
        }
        return usersEntityGroup;
    }

    private User createUser(SignUpRequest signUpRequest, SelfRegistrationParams selfRegistrationParams, Customer savedCustomer) throws SconnectException {
        User user = new User();
        Map<SignUpFieldId, String> signUpRequestFields = signUpRequest.getFields();
        user.setFirstName(signUpRequestFields.get(FIRST_NAME));
        user.setLastName(signUpRequestFields.get(LAST_NAME));
        user.setEmail(signUpRequestFields.get(EMAIL));
        user.setPhone(signUpRequestFields.get(PHONE));
        user.setAuthority(Authority.CUSTOMER_USER);
        user.setTenantId(savedCustomer.getTenantId());
        user.setCustomerId(savedCustomer.getId());
        ObjectNode objectNode = JacksonUtil.newObjectNode();
        objectNode.put("lang", "en_US");

        Optional.ofNullable(selfRegistrationParams.getDefaultDashboard())
                .ifPresent(dashboardParams -> {
                    objectNode.put(ControllerConstants.DEFAULT_DASHBOARD, dashboardParams.getId());
                    objectNode.put(ControllerConstants.DEFAULT_DASHBOARD_FULLSCREEN, dashboardParams.isFullscreen());
                });
        Optional.ofNullable(selfRegistrationParams.getHomeDashboard())
                .ifPresent(homeDashboardParams -> {
                    objectNode.put(HOME_DASHBOARD_ID, homeDashboardParams.getId());
                    objectNode.put(HOME_DASHBOARD_HIDE_TOOLBAR, homeDashboardParams.isHideToolbar());
                });
        user.setAdditionalInfo(objectNode);

        return checkNotNull(userService.saveUser(savedCustomer.getTenantId(), user));
    }

    private Customer createCustomer(SignUpRequest signUpRequest, SelfRegistrationParams selfRegistrationParams, TenantId tenantId) throws SconnectException {
        Customer customer = new Customer();

        customer.setTenantId(tenantId);
        String customerTitlePrefix = Optional.ofNullable(selfRegistrationParams.getCustomerTitlePrefix()).orElse("");
        Map<SignUpFieldId, String> signUpRequestFields = signUpRequest.getFields();
        customer.setTitle(customerTitlePrefix + signUpRequestFields.get(EMAIL));
        customer.setOwnerId(tenantId);
        customer.setEmail(signUpRequestFields.get(EMAIL));
        customer.setCountry(signUpRequestFields.get(COUNTRY));
        customer.setState(signUpRequestFields.get(STATE));
        customer.setCity(signUpRequestFields.get(CITY));
        customer.setAddress(signUpRequestFields.get(ADDRESS));
        customer.setAddress2(signUpRequestFields.get(ADDRESS2));
        customer.setZip(signUpRequestFields.get(ZIP));
        customer.setPhone(signUpRequestFields.get(PHONE));
        customer.setCustomMenuId(selfRegistrationParams.getCustomMenuId());

        Customer savedCustomer = checkNotNull(customerService.saveCustomer(customer));
        if (selfRegistrationParams.getCustomerGroupId() != null) {
            entityGroupService.addEntityToEntityGroup(tenantId, selfRegistrationParams.getCustomerGroupId(), savedCustomer.getId());
        }
        return savedCustomer;
    }

    private UserCredentials saveUserCredentials(User savedUser, SignUpRequest signUpRequest) {
        UserCredentials userCredentials = userService.findUserCredentialsByUserId(savedUser.getTenantId(), savedUser.getId());
        userCredentials.setPassword(passwordEncoder.encode(signUpRequest.getFields().get(PASSWORD)));

        userService.saveUserCredentials(savedUser.getTenantId(), userCredentials);
        return userCredentials;
    }

    private void validateAppSecret(SignUpRequest signUpRequest) {
        MobileApp mobileApp = mobileAppService.findMobileAppByPkgNameAndPlatformType(signUpRequest.getPkgName(), signUpRequest.getPlatform());
        if (StringUtils.isEmpty(signUpRequest.getAppSecret()) || !signUpRequest.getAppSecret().equals(mobileApp.getAppSecret())) {
            throw new DataValidationException(INVALID_APP_SECRET);
        }
    }

    private MobileAppBundle checkMobileSRSettings(String pkgName, PlatformType platform) throws SconnectException {
        MobileAppBundle mobileAppBundle = mobileAppBundleService.findMobileAppBundleByPkgNameAndPlatform(TenantId.SYS_TENANT_ID, pkgName, platform, false);
        checkNotNull(mobileAppBundle, MOBILE_APP_BUNDLE_WAS_NOT_FOUND);
        checkNotNull(mobileAppBundle.getSelfRegistrationParams(), SELF_REGISTRATION_SETTINGS_WAS_NOT_FOUND);
        return mobileAppBundle;
    }

    private WhiteLabeling checkWebSRSettings(String domain) throws SconnectException {
        WhiteLabeling whiteLabeling = whiteLabelingService.findWhiteLabelingByDomainAndType(domain, SELF_REGISTRATION);
        checkNotNull(whiteLabeling, WL_SETTINGS_WAS_NOT_FOUND);
        checkNotNull(whiteLabeling.getSettings(), SELF_REGISTRATION_SETTINGS_WAS_NOT_FOUND);
        return whiteLabeling;
    }

    private void validateSelfRegistrationAllowed(SelfRegistrationParams selfRegistrationParams) {
        if (selfRegistrationParams.getEnabled() != null && !selfRegistrationParams.getEnabled()) {
            throw new DataValidationException(SELF_REGISTRATION_SETTINGS_IS_NOT_ALLOWED);
        }
    }

}
