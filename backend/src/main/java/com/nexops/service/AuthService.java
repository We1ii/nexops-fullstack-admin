package com.nexops.service;

import com.nexops.dto.LoginRequest;
import com.nexops.dto.PasswordChangeRequest;
import com.nexops.dto.ProfileUpdateRequest;

import java.util.Map;

public interface AuthService {

    Map<String, Object> health();

    Map<String, Object> login(LoginRequest request, String clientIp);

    void logout(String authorizationHeader);

    Map<String, Object> currentUserProfile();

    Map<String, Object> updateProfile(ProfileUpdateRequest req);

    void changePassword(PasswordChangeRequest req);
}
