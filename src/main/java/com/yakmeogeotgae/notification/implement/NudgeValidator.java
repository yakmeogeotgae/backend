package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.family.implement.FamilyMemberReader;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.notification.dto.result.WaitingReceiver;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NudgeValidator {

    private final FamilyMemberReader familyMemberReader;
    private final NudgeReader nudgeReader;

    public void validateDose(DoseToNudge dose) {
        if (dose.record() != null) {
            throw CustomException.withData(ErrorCode.DOSE_ALREADY_RECORDED, dose.record());
        }
        if (dose.prescriptionEnded()) {
            throw new CustomException(ErrorCode.NUDGE_PRESCRIPTION_ENDED);
        }
    }

    public void validateReceivers(Long familyId, List<Long> receiverIds, LocalDateTime now) {
        List<Long> memberIds = familyMemberReader.findMemberIds(familyId);
        if (!memberIds.containsAll(receiverIds)) {
            throw new CustomException(ErrorCode.DEFAULT_NOT_FOUND);
        }

        List<WaitingReceiver> waitingReceivers = nudgeReader.findWaitingReceivers(familyId, receiverIds, now);
        if (!waitingReceivers.isEmpty()) {
            throw CustomException.withData(ErrorCode.NUDGE_RECEIVER_WAITING, waitingReceivers);
        }
    }

}
