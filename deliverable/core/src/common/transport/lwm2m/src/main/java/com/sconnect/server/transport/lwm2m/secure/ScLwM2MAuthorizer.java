// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.secure;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.leshan.core.SecurityMode;
import org.eclipse.leshan.core.peer.LwM2mPeer;
import org.eclipse.leshan.core.peer.X509Identity;
import org.eclipse.leshan.core.request.UplinkRequest;
import org.eclipse.leshan.server.registration.Registration;
import org.eclipse.leshan.server.security.Authorization;
import org.eclipse.leshan.server.security.Authorizer;
import org.eclipse.leshan.server.security.SecurityChecker;
import org.eclipse.leshan.server.security.SecurityInfo;
import org.springframework.stereotype.Component;
import com.sconnect.server.queue.util.ScLwM2mTransportComponent;
import com.sconnect.server.transport.lwm2m.server.client.LwM2MAuthException;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClientContext;
import com.sconnect.server.transport.lwm2m.server.store.ScLwM2MDtlsSessionStore;
import com.sconnect.server.transport.lwm2m.server.store.ScMainSecurityStore;

import java.util.Arrays;

@Component
@RequiredArgsConstructor
@ScLwM2mTransportComponent
@Slf4j
public class ScLwM2MAuthorizer implements Authorizer {

    private final ScLwM2MDtlsSessionStore sessionStorage;
    private final ScMainSecurityStore securityStore;
    private final SecurityChecker securityChecker = new SecurityChecker();
    private final LwM2mClientContext clientContext;

    @Override
    public Authorization isAuthorized(UplinkRequest<?> request, Registration registration, LwM2mPeer sender) {
        SecurityInfo expectedSecurityInfo = null;
        if (securityStore != null) expectedSecurityInfo = securityStore.getByEndpoint(registration.getEndpoint());
        if (securityChecker.checkSecurityInfo(registration.getEndpoint(), sender, expectedSecurityInfo)) {
            if (sender.getIdentity() instanceof X509Identity) {
                ScX509DtlsSessionInfo sessionInfo = sessionStorage.get(registration.getEndpoint());
                if (sessionInfo != null) {
                    // X509 certificate is valid and matches endpoint.
                    clientContext.registerClient(registration, sessionInfo.getCredentials());
                }
            }
            try {
                if (expectedSecurityInfo != null && expectedSecurityInfo.usePSK() && expectedSecurityInfo.getEndpoint().equals(SecurityMode.NO_SEC.toString())
                        && expectedSecurityInfo.getPskIdentity().equals(SecurityMode.NO_SEC.toString())
                        && Arrays.equals(SecurityMode.NO_SEC.toString().getBytes(), expectedSecurityInfo.getPreSharedKey())) {
                    return Authorization.declined();
                }
            } catch (LwM2MAuthException e) {
                log.info("Registration failed: FORBIDDEN, endpointId: [{}]", registration.getEndpoint());
                return Authorization.declined();
            }
            return Authorization.approved();
        } else {
            return Authorization.declined();
        }
    }
}
