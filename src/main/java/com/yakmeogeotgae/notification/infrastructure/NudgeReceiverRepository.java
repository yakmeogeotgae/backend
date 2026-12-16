package com.yakmeogeotgae.notification.infrastructure;

import com.yakmeogeotgae.notification.domain.NudgeReceiver;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NudgeReceiverRepository extends JpaRepository<NudgeReceiver, Long> {

}
