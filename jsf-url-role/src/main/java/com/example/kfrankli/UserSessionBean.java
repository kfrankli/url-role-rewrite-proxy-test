package com.example.kfrankli;

import javax.annotation.PostConstruct;
import javax.faces.bean.ManagedBean;
import javax.faces.bean.RequestScoped;
import javax.faces.context.ExternalContext;
import javax.faces.context.FacesContext;
import java.util.Map;

@ManagedBean(name = "userBean")
@RequestScoped
public class UserSessionBean {

    private String username;
    private String role;

    @PostConstruct
    public void init() {
        // Access the ExternalContext from FacesContext
        ExternalContext ec = FacesContext.getCurrentInstance().getExternalContext();
        
        // Grab the parameter map
        Map<String, String> params = ec.getRequestParameterMap();
        System.out.println(params);

        // Extract values based on URL keys: ?user=John&role=Admin
        this.username = params.getOrDefault("user", "Guest");
        this.role = params.getOrDefault("role", "Unknown");
    }

    public String getUsername() { 
        return username; 
    }

    public String getRole() { 
        return role; 
    }
}