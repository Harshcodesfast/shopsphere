package com.ecommerce.user.service;

import com.ecommerce.user.entity.User;
import com.ecommerce.user.dto.AuthResponse;

public interface RefreshTokenService {

    String createRefreshToken(User user);

    AuthResponse refreshAccessToken(String rawToken);
    
    void revokeRefreshToken(String rawToken);
    
    void revokeAllRefreshTokens(Long userId);
    
}