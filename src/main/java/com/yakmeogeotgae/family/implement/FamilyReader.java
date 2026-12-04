package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FamilyReader {

    private final FamilyRepository familyRepository;

    /** 회원이 구성원으로 속한 가족을 찾는다. */
    public List<Family> findJoinedBy(Long memberId) {
        return familyRepository.findJoinedBy(memberId);
    }

}
