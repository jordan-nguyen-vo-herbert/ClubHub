package com.clubhub.service;

import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Member;
import com.clubhub.repository.MemberRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// The one place a club gets a new President, FR-011 (specs/features/my-clubs/)
// A club always has exactly one President (FR-009-11, NFR-011-03), so whoever held the office becomes Vice President
// in the same step. The President's handover on My Clubs calls it, and so can the administrator's role change
@Service
public class MembershipService {
    private final MemberRepository memberRepository;
    private final NotificationService notificationService;

    public MembershipService(MemberRepository memberRepository, NotificationService notificationService) { // Spring passes both in automatically
        this.memberRepository = memberRepository;
        this.notificationService = notificationService;
    }

    /**
     * Makes a member the club's President. The previous President becomes Vice President, and each member whose role
     * changed is notified (FR-005-05). Nothing changes, and nothing is sent, if the member is already President.
     * One transaction, so the club is never saved with two Presidents or none.
     *
     * @param club   the club whose President changes
     * @param member the membership that becomes President, already checked to belong to this club
     */
    @Transactional
    public void makePresident(Club club, Member member) {
        if (member.getRole() == ClubRole.PRESIDENT) {
            return;
        }
        for (Member other : memberRepository.findByClub(club)) {
            if (other.getRole() == ClubRole.PRESIDENT) { // never member itself, which isn't President yet
                other.changeRole(ClubRole.VICEPRESIDENT); // the previous President steps down
                memberRepository.save(other);
                notificationService.roleChanged(club, other);
            }
        }
        member.changeRole(ClubRole.PRESIDENT);
        memberRepository.save(member);
        notificationService.roleChanged(club, member);
    }
}
