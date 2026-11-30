package com.senac.viajaapi;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountDeletionService {
    private final UserRepository users;
    private final UserInterestRepository interests;
    private final SavedLocalRepository saved;
    private final ReviewRepository reviews;
    private final TripRepository trips;
    private final TripMemoRepository memos;
    private final TripNoteRepository notes;
    private final TripLocalRepository stops;
    private final TripChecklistRepository checklist;
    private final TripExpenseRepository expenses;
    private final MediaRepository media;
    private final AiTurnRepository turns;
    private final AiSessionRepository sessions;
    private final RecoveryTokenRepository recovery;
    private final GoogleAttemptRepository googleAttempts;
    private final StripeMembershipRepository memberships;
    private final PasswordEncoder passwords;

    public AccountDeletionService(UserRepository users,UserInterestRepository interests,SavedLocalRepository saved,
            ReviewRepository reviews,TripRepository trips,TripMemoRepository memos,TripNoteRepository notes,
            TripLocalRepository stops,TripChecklistRepository checklist,TripExpenseRepository expenses,
            MediaRepository media,AiTurnRepository turns,AiSessionRepository sessions,
            RecoveryTokenRepository recovery,GoogleAttemptRepository googleAttempts,
            StripeMembershipRepository memberships,PasswordEncoder passwords){
        this.users=users;
        this.interests=interests;
        this.saved=saved;
        this.reviews=reviews;
        this.trips=trips;
        this.memos=memos;
        this.notes=notes;
        this.stops=stops;
        this.checklist=checklist;
        this.expenses=expenses;
        this.media=media;
        this.turns=turns;
        this.sessions=sessions;
        this.recovery=recovery;
        this.googleAttempts=googleAttempts;
        this.memberships=memberships;
        this.passwords=passwords;
    }

    @Transactional
    public void delete(Long ownerId,String currentPassword){
        User user=users.lockById(ownerId).orElseThrow();
        if(user.getPasswordHash()!=null&&(currentPassword==null||!passwords.matches(currentPassword,user.getPasswordHash())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Current password required to delete account");
        turns.deleteByOwnerId(ownerId);
        sessions.deleteByOwnerId(ownerId);
        recovery.deleteByOwnerId(ownerId);
        googleAttempts.deleteByOwnerId(ownerId);
        memberships.deleteById(ownerId);
        reviews.deleteByUserId(ownerId);
        saved.deleteByUserId(ownerId);
        interests.deleteById_UserId(ownerId);
        for(Trip trip:trips.findAllByUserId(ownerId)){
            Long tripId=trip.getId();
            memos.deleteByTripId(tripId);
            notes.deleteByTripId(tripId);
            checklist.deleteByTripId(tripId);
            expenses.deleteByTripId(tripId);
            media.deleteByEntityTypeAndEntityId("trip",tripId);
            stops.deleteById_TripId(tripId);
            trips.deleteById(tripId);
        }
        media.deleteByEntityTypeAndEntityId("user",ownerId);
        users.delete(user);
    }
}
