# Red Hat JBoss EAP 6 Identity Injection Proxy

This repository demonstrates a "Gateway" architecture for JBoss EAP 6. It uses a reverse proxy to invisibly inject user identity and roles from a secure portal into a backend application using URL parameters.

## Overview

The solution consists of two main components:

1. **Proxy Portal**: A gateway application that authenticates users against the JBoss `ApplicationRealm` and forwards requests to the backend.

2. **Backend JSF App**: A target application (`jsf-url-role`) that consumes identity data passed through the URL.

## How It Works

### 1. Identity Extraction & Injection

The `IdentityInjectingProxy` extends Smiley's HTTP Proxy Servlet. When a request is intercepted:

* It retrieves the authenticated username using `servletRequest.getRemoteUser()`.
* It checks for specific JBoss roles (e.g., "Developer") via `servletRequest.isUserInRole()`.
* It appends these values as `user` and `role` query parameters to the target URI.

### 2. Backend Consumption

The backend application uses a Managed Bean (`UserSessionBean`) to process the incoming request:

* The `@PostConstruct` method accesses the `ExternalContext` to grab the request parameter map.
* It extracts the injected `user` and `role` values to populate the session.
* The data is then displayed on the `index.xhtml` page using JSF expression language (e.g., `#{userBean.username}`).

## Key Components

* **`IdentityInjectingProxy.java`**: The core logic that rewrites outgoing requests to include security context.
* **`UserSessionBean.java`**: A request-scoped bean that captures URL parameters for use within the JSF lifecycle.
* **`index.xhtml`**: The presentation layer that displays the injected user information.

## Areas of Improvment or Concern

While this approach keeps parameters invisible to the user's browser address bar, it introduces several risks:

* **URL Parameter Spoofing**
  The biggest issue is that app-server1 is trusting parameters (user and role) passed via the query string.

  If a user discovers the IP or port of app-server1, they can bypass the proxy entirely. They can manually type `?user=Admin&role=Admin` into their browser and the app will likely grant them access.

* **Session Management Mismatch**
  JSF (JavaServer Faces) relies heavily on HttpSession.

  You now have two sessions: one on web-portal-proxy and one on app-server1. If the proxy doesn't handle cookies correctly, JSF view state will break (you'll get ViewExpiredException).

  Ensure the ProxyServlet is configured to preserve cookies. Since this is using Smiley's Proxy, it handles cookie path translation, but you must ensure the JSESSIONID from the backend is passed back to the user’s browser.

* **The "Double-Hop" Performance Penalty**
  The Flaw: Every single request (images, CSS, JS, and AJAX) is being read by the proxy server into memory and then written out to the client. This doubles the bandwidth usage on your internal network and increases latency.

  Configure the proxy to only handle the initial JSF page requests, or use a more performant solution like AJP (Apache JServ Protocol). EAP 6 supports AJP, which is binary and much faster than standard HTTP proxying for internal JBoss-to-JBoss communication.

* **Hardcoded Routing**
  Adding more app servers requires modifying web.xml, recompiling, and redeploying the proxy portal.

  Consider using mod_cluster. This is the native EAP 6 way to do this. The app servers "advertise" themselves to the proxy. The proxy automatically discovers them and handles load balancing without having to manually map /app1/ or /app2/.

* **Passing Security via GET**
  Even though the parameters are "invisible" to the end-user's browser address bar, they still appear in the access logs of app-server1.

  Use HTTP Headers (e.g., X-Forwarded-User). Headers are generally not logged by default, making them a more private way to pass identity than query strings.

* **Insecure Transportation**
  Unless the entire path is secured with SSL/TLS, the identity parameters are transmitted across the internal network in plain text.

## How to Build and Run

It is assumed that Java 6 is the installed JVM.

This guide provides a structured, copy-paste sequence of commands to set up your environment. It handles the extraction, configuration, build, and deployment for both the backend and proxy servers.

### **Terminal 1: Backend App Server (Port 8180)**

This terminal sets up the target JSF application that consumes the injected identity.

```bash
# 1. Prepare JBoss EAP 6.4 Environment
cp ~/Downloads/jboss-eap-6.4.0.zip .
unzip jboss-eap-6.4.0.zip -d app-srvr

# 2. Clean and Build the JSF Backend Application
# Based on project structure
cd ./jsf-url-role/
mvn clean install
cd ..

# 3. Deploy the WAR to the Backend Server
rm -rf ./app-srvr/jboss-eap-6.4/standalone/deployments/jsf-url-role.war*
cp ./jsf-url-role/target/jsf-url-role.war ./app-srvr/jboss-eap-6.4/standalone/deployments/

# 4. Start Server with Port Offset 100 (HTTP Port: 8180)
./app-srvr/jboss-eap-6.4/bin/standalone.sh -Djboss.socket.binding.port-offset=100

```

---

### **Terminal 2: Proxy Portal Server (Port 8080)**

This terminal configures the security realm and the reverse proxy gateway.

```bash
# 1. Prepare JBoss EAP 6.4 Environment
cp ~/Downloads/jboss-eap-6.4.0.zip .
unzip jboss-eap-6.4.0.zip -d jboss-proxy

# 2. Configure Security Realm (Add User with Developer Role)
# Creates user 'shadowman' for the ApplicationRealm
./jboss-proxy/jboss-eap-6.4/bin/add-user.sh -a -g Developer -p JBossRocks#123 -u shadowman 

# 3. Clean and Build the Proxy Portal
# Uses IdentityInjectingProxy.java logic
cd ./proxy-portal/
mvn clean package
cd ..

# 4. Deploy the WAR to the Proxy Server
rm -rf ./jboss-proxy/jboss-eap-6.4/standalone/deployments/proxy-portal.war*
cp ./proxy-portal/target/proxy-portal.war ./jboss-proxy/jboss-eap-6.4/standalone/deployments/

# 5. Start Server on Default Port (HTTP Port: 8080)
./jboss-proxy/jboss-eap-6.4/bin/standalone.sh 

```

---

### **Verification Steps**

| Action | URL | Expectation |
| --- | --- | --- |
| **Launch Portal** | `http://localhost:8080/proxy-portal/` | View the landing page with the "Launch" link. |
| **Authenticate** | N/A | Log in as `shadowman` / `JBossRocks#123` when prompted. |
| **View Injection** | `http://localhost:8080/proxy-portal/app1/` | Displays Username: **shadowman** and Role: **developer**. |

