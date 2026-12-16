package com.yakmeogeotgae.notification.implement;

import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.notification.domain.Nudge;
import com.yakmeogeotgae.notification.dto.result.ReceiverToNudge;
import com.yakmeogeotgae.notification.dto.result.WaitingReceiver;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeWithReceiver;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NudgeReader {

    private final NudgeRepository nudgeRepository;
    private final FamilyReader familyReader;

    public List<ReceiverToNudge> findReceivers(Long familyId, Long senderId, LocalDateTime now) {
        List<Member> members = familyReader.findMembers(familyId)
            .stream()
            .filter(member -> !member.isSameAs(senderId))
            .toList();
        List<Long> memberIds = members.stream()
            .map(Member::getId)
            .toList();

        Map<Long, LocalDateTime> availableAts = findWaitingReceivers(familyId, memberIds, now).stream()
            .collect(Collectors.toMap(WaitingReceiver::memberId, WaitingReceiver::availableAt));
        List<ReceiverToNudge> receivers = members.stream()
            .map(member -> ReceiverToNudge.of(member, availableAts.get(member.getId())))
            .toList();

        return receivers;
    }

    /**
     * 다른 가족에서 받은 잔소리는 보지 않는다. 앞의 대기가 끝나는 때에 다른 구성원이 다시 보내면 한 구성원의 잔소리가 둘 나온다. 그때는 나중 것으로 알려 준다.
     */
    public List<WaitingReceiver> findWaitingReceivers(Long familyId, List<Long> memberIds, LocalDateTime now) {
        LocalDateTime waitingStart = Nudge.waitingStartAt(now);
        Map<Long, NudgeWithReceiver> lastNudges = nudgeRepository
            .findSentAfter(familyId, memberIds, waitingStart, EntityStatus.ACTIVE)
            .stream()
            .collect(
                Collectors.toMap(
                    found -> found.getReceiver().getId(),
                    Function.identity(),
                    BinaryOperator.maxBy(Comparator.comparing(found -> found.getNudge().getSentAt())),
                    LinkedHashMap::new
                )
            );
        List<WaitingReceiver> waitingReceivers = lastNudges.values()
            .stream()
            .map(found -> WaitingReceiver.of(found.getReceiver(), found.getNudge()))
            .toList();

        return waitingReceivers;
    }

}
