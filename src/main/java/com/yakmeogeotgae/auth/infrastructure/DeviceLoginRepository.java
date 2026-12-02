package com.yakmeogeotgae.auth.infrastructure;

import com.yakmeogeotgae.auth.domain.DeviceLogin;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceLoginRepository extends JpaRepository<DeviceLogin, Long> {

}
