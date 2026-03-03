package com.example.kfrankli;

import org.mitre.dsmiley.httpproxy.ProxyServlet;
import javax.servlet.http.HttpServletRequest;

public class IdentityInjectingProxy extends ProxyServlet {

    @Override
    protected String rewriteUrlFromRequest(HttpServletRequest servletRequest) {
        // get the base target uri from the web.xml init-param
        String targetUri = getTargetUri(servletRequest);
        
        // get user identity from JBoss Application Realm
        String user = servletRequest.getRemoteUser();
        if (user == null) {
            user = "anonymous";
        }
        
        // determine role
        String role = "guest";
        if (servletRequest.isUserInRole("Developer")) {
            role = "developer";
        } else if (servletRequest.isUserInRole("Admin")) {
            role = "guest";
        }

        // construct the full proxied URL with hidden params
        StringBuilder uri = new StringBuilder(targetUri);
        
        // append the "invisible" user and role credentials
        uri.append(uri.indexOf("?") < 0 ? "?" : "&");
        uri.append("user=").append(user);
        uri.append("&role=").append(role);

        return uri.toString();
    }
}