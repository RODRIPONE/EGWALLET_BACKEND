package com.egwallet.server.user.repository;

import com.egwallet.server.user.entity.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {
    List<DeviceToken> findByUserId(Long userId);
    Optional<DeviceToken> findByUserIdAndFcmToken(Long userId, String fcmToken);
    void deleteByUserIdAndFcmToken(Long userId, String fcmToken);
}
