package com.danlouis.ttrpgmanager.service;

import static com.danlouis.ttrpgmanager.entity.CampaignMembershipStatus.APPROVED;
import static com.danlouis.ttrpgmanager.entity.CampaignMembershipStatus.INACTIVE;
import static com.danlouis.ttrpgmanager.entity.CampaignMembershipStatus.PENDING;
import static com.danlouis.ttrpgmanager.entity.CampaignMembershipStatus.REJECTED;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.danlouis.ttrpgmanager.entity.Campaign;
import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.CharacterCampaign;
import com.danlouis.ttrpgmanager.entity.CharacterCampaignId;
import com.danlouis.ttrpgmanager.entity.GameSystem;
import com.danlouis.ttrpgmanager.entity.User;
import com.danlouis.ttrpgmanager.repository.CampaignRepository;
import com.danlouis.ttrpgmanager.repository.CharacterCampaignRepository;
import com.danlouis.ttrpgmanager.repository.CharacterRepository;
import com.danlouis.ttrpgmanager.repository.UserRepository;

/**
 * Provides business logic for managing character-campaign memberships
 *
 * This includes handling membership requests, approvals, rejections, and role-based access control.
 * It ensures that only authorized users can perform actions on character-campaign memberships.
 *
 * @author Daniel Louis
 */
@Service
@Transactional(readOnly = true)
public class CharacterCampaignService {

    private final CharacterCampaignRepository memberships;
    private final CharacterRepository characters;
    private final CampaignRepository campaigns;
    private final UserRepository users;

    /**
     * Constructs a new CharacterCampaignService with the specified repositories.
     *
     * @param memberships the repository for character-campaign memberships
     * @param characters the repository for characters
     * @param campaigns the repository for campaigns
     * @param users the repository for users
     */
    public CharacterCampaignService(CharacterCampaignRepository memberships, CharacterRepository characters,
            CampaignRepository campaigns, UserRepository users) {
        this.memberships = memberships;
        this.characters = characters;
        this.campaigns = campaigns;
        this.users = users;
    }

    /**
     * Retrieves the currently authenticated user based on the provided username.
     *
     * @param username the username of the currently authenticated user
     * @return the authenticated User object
     * @throws SecurityException if the user is not signed in or not enabled
     */
    private User actor(String username) {
        if (username == null) {
            throw new SecurityException("Sign in first.");
        }
        User user = users.findByUsername(username)
                .orElseThrow(() -> new SecurityException("Sign in first."));
        if (!user.isEnabled()) {
            throw new SecurityException("Sign in first.");
        }
        return user;
    }

    /**
     * Requires a management role when acting on behalf of a Campaign.
     *
     * @param user the user to check for the required role
     * @throws SecurityException if the user does not have the required role
     */
    private void requireCampaignRole(User user) {
        String role = user.getRole().getRoleName();
        if (!List.of("GAME_MASTER", "GAME_DESIGNER", "ADMINISTRATOR").contains(role)) {
            throw new SecurityException("Switch to Game Master or Game Designer to manage a Campaign.");
        }
    }

    /**
     * Determines if the given user owns the specified username.
     *
     * @param owner the user to check ownership for
     * @param username the username to check against
     * @return true if the user owns the username, false otherwise
     */
    private boolean owns(User owner, String username) {
        return owner != null && username != null && username.equals(owner.getUsername());
    }

    /**
     * Determines if the game system is usable (not deleted or flagged).
     *
     * @param system the game system to check
     * @return true if the game system is usable, false otherwise
     */
    private boolean usable(GameSystem system) {
        return system != null && !system.isDeleted() && !system.isFlagged();
    }

    /**
     * Determines if the character and campaign are compatible based on their game systems and status.
     *
     * @param character the character to check
     * @param campaign the campaign to check
     * @return true if the character and campaign are compatible, false otherwise
     */
    private boolean compatible(Character character, Campaign campaign) {
        return !character.isDeleted() && !character.isFlagged() && !campaign.isDeleted()
                && !campaign.isFlagged() && campaign.isActive()
                && usable(character.getGameSystem()) && usable(campaign.getGameSystem())
                && Objects.equals(character.getGameSystem().getGameSystemId(), campaign.getGameSystem().getGameSystemId());
    }

    /**
     * Determines if the character is public and accessible.
     *
     * @param c the character to check
     * @return true if the character is public and accessible, false otherwise
     */
    private boolean publicCharacter(Character c) {
        return !c.isDeleted() && !c.isFlagged() && usable(c.getGameSystem())
                && c.getGameSystem().isPublic() && c.getVisibility() == Character.Visibility.Public;
    }

    /**
     * Determines if the campaign is public and accessible.
     *
     * @param c the campaign to check
     * @return true if the campaign is public and accessible, false otherwise
     */
    private boolean publicCampaign(Campaign c) {
        return !c.isDeleted() && !c.isFlagged() && usable(c.getGameSystem())
                && c.getGameSystem().isPublic() && c.isPublic();
    }

    /**
     * Determines if the user is part of the party for the given character-campaign membership.
     *
     * @param m the character-campaign membership to check
     * @param username the username of the user to check
     * @return true if the user is part of the party, false otherwise
     */
    private boolean party(CharacterCampaign m, String username) {
        return owns(m.getCharacter().getOwner(), username) || owns(m.getCampaign().getOwner(), username);
    }

    /**
     * Determines if the user is a reviewer for the given character-campaign membership.
     *
     * @param m the character-campaign membership to check
     * @param username the username of the user to check
     * @return true if the user is a reviewer for the membership, false otherwise
     */
    private boolean reviewer(CharacterCampaign m, String username) {
        return party(m, username) && !owns(m.getRequestedBy(), username)
                && (owns(m.getRequestedBy(), m.getCharacter().getOwner().getUsername())
                || owns(m.getRequestedBy(), m.getCampaign().getOwner().getUsername()));
    }

    /**
     * Ensures that a character and campaign are compatible and that the character is available for membership.
     *
     * @param c the character to check
     * @param campaign the campaign to check
     * @throws IllegalArgumentException if the character and campaign are not compatible or the character is already in a campaign
     */
    private void requireAvailable(Character c, Campaign campaign) {
        if (!compatible(c, campaign)) {
            throw new IllegalArgumentException("Both records must be available and use the same Game System.");
        }
        if (memberships.existsByCharacter_CharacterIdAndMembershipStatus(c.getCharacterId(), APPROVED)) {
            throw new IllegalArgumentException("This Character already belongs to a Campaign.");
        }
    }

    /**
     * Retrieves the campaign for character creation, ensuring it is available and accessible by the user.
     *
     * @param campaignId the ID of the campaign
     * @param username the username of the requesting user
     * @return the campaign if available and accessible
     */
    public Campaign creationCampaign(Long campaignId, String username) {
        actor(username);
        Campaign campaign = campaigns.findById(campaignId)
                .orElseThrow(() -> new IllegalArgumentException("Campaign unavailable."));
        if (campaign.isDeleted() || campaign.isFlagged() || !campaign.isActive()
                || !usable(campaign.getGameSystem()) || !campaign.getGameSystem().isActive()
                || (!owns(campaign.getOwner(), username) && !publicCampaign(campaign))) {
            throw new IllegalArgumentException("Campaign unavailable for Character creation.");
        }
        return campaign;
    }

    /**
     * Requests membership for a character in a campaign.
     *
     * @param characterId the ID of the character
     * @param campaignId the ID of the campaign
     * @param username the username of the requesting user
     */
    @Transactional
    public void request(Long characterId, Long campaignId, String username) {
        User user = actor(username);
        Character c = characters.findById(characterId).orElseThrow(() -> new IllegalArgumentException("Character unavailable."));
        Campaign campaign = campaigns.findById(campaignId).orElseThrow(() -> new IllegalArgumentException("Campaign unavailable."));
        boolean charOwner = owns(c.getOwner(), username), campaignOwner = owns(campaign.getOwner(), username);
        if (campaignOwner) requireCampaignRole(user);
        if ((!charOwner && !campaignOwner) || (!charOwner && !publicCharacter(c))
                || (!campaignOwner && !publicCampaign(campaign))) {
            throw new SecurityException("Request not authorized.");
        }
        requireAvailable(c, campaign);
        CharacterCampaign m = memberships.findById(new CharacterCampaignId(characterId, campaignId))
                .orElseGet(() -> new CharacterCampaign(c, campaign, user));
        if (m.getMembershipStatus() == APPROVED || (memberships.existsById(m.getId()) && m.getMembershipStatus() == PENDING)) {
            throw new IllegalArgumentException("A request or membership already exists.");
        }
        m.setRequestedBy(user);
        m.setRequestedAt(LocalDateTime.now());
        m.setReviewedAt(charOwner && campaignOwner ? LocalDateTime.now() : null);
        m.setMembershipStatus(charOwner && campaignOwner ? APPROVED : PENDING);
        memberships.saveAndFlush(m);
    }

    /**
     * Reviews a pending membership request for a character in a campaign.
     *
     * @param characterId the ID of the character
     * @param campaignId the ID of the campaign
     * @param username the username of the reviewing user
     * @param approve true to approve the request, false to reject
     */
    @Transactional
    public void review(Long characterId, Long campaignId, String username, boolean approve) {
        User user = actor(username);
        CharacterCampaign m = memberships.findForUpdate(new CharacterCampaignId(characterId, campaignId))
                .orElseThrow(() -> new IllegalArgumentException("Membership unavailable."));
        if (owns(m.getCampaign().getOwner(), username) && !owns(m.getCharacter().getOwner(), username)) {
            requireCampaignRole(user);
        }
        if (!reviewer(m, username)) {
            throw new SecurityException("Only the receiving owner may review this request.");
        }
        if (m.getMembershipStatus() != PENDING) {
            throw new IllegalArgumentException("Request is no longer pending.");
        }
        if (approve) {
            requireAvailable(m.getCharacter(), m.getCampaign());
        }
        m.setMembershipStatus(approve ? APPROVED : REJECTED);
        m.setReviewedAt(LocalDateTime.now());
        memberships.saveAndFlush(m);
    }

    /**
     * Withdraws a pending membership request initiated by the user.
     *
     * @param characterId the ID of the character
     * @param campaignId the ID of the campaign
     * @param username the username of the requesting user
     */
    @Transactional
    public void withdraw(Long characterId, Long campaignId, String username) {
        User user = actor(username);
        CharacterCampaign m = memberships.findForUpdate(new CharacterCampaignId(characterId, campaignId))
                .orElseThrow(() -> new IllegalArgumentException("Membership unavailable."));
        if (owns(m.getCampaign().getOwner(), username) && !owns(m.getCharacter().getOwner(), username)) {
            requireCampaignRole(user);
        }
        if (!party(m, username) || !owns(m.getRequestedBy(), username)) {
            throw new SecurityException("Only the requesting owner may withdraw this request.");
        }
        if (m.getMembershipStatus() != PENDING) {
            throw new IllegalArgumentException("Request is no longer pending.");
        }
        memberships.delete(m);
        memberships.flush();
    }

    /**
     * Do not expose artwork or profile details if visibility changed after a
     * request.
     *
     * @param m the character-campaign membership
     * @param context the context in which the request is being viewed ("campaign" or "character")
     * @param username the username of the viewer
     * @return true if the viewer can see the request record, false otherwise
     */
    public boolean canViewRequestRecord(CharacterCampaign m, String context, String username) {
        if (!party(m, username)) {
            return false;
        }
        if ("campaign".equals(context)) {
            Character c = m.getCharacter();
            return !c.isDeleted() && (owns(c.getOwner(), username) || publicCharacter(c)
                    || canViewCampaignOnly(c, username));
        }
        if ("character".equals(context)) {
            Campaign c = m.getCampaign();
            return !c.isDeleted() && (owns(c.getOwner(), username) || publicCampaign(c)
                    || participant(c, username));
        }
        return false;
    }

    /**
     * Allows a character to leave a campaign if they are an active participant.
     *
     * @param characterId the ID of the character leaving the campaign
     * @param campaignId the ID of the campaign being left
     * @param username the username of the character owner
     */
    @Transactional
    public void leave(Long characterId, Long campaignId, String username) {

        CharacterCampaign m = memberships.findForUpdate(new CharacterCampaignId(characterId, campaignId))
                .orElseThrow(() -> new IllegalArgumentException("Membership unavailable."));
        if (!party(m, username)) {
            throw new SecurityException("Membership not authorized.");
        }
        if (m.getMembershipStatus() != APPROVED) {
            throw new IllegalArgumentException("Membership is not active.");
        }
        m.setMembershipStatus(INACTIVE);
        memberships.saveAndFlush(m);
    }

    /**
     * Checks if a user is a participant in a campaign.
     *
     * @param campaign the campaign to check
     * @param username the username of the user
     * @return true if the user is a participant, false otherwise
     */
    public boolean participant(Campaign campaign, String username) {
        if (username == null || campaign.isDeleted() || campaign.isFlagged() || !usable(campaign.getGameSystem())) {
            return false;
        }
        return owns(campaign.getOwner(), username) || memberships
                .findByCampaign_CampaignIdAndMembershipStatusOrderByCharacter_CharacterNameAsc(campaign.getCampaignId(), APPROVED)
                .stream().anyMatch(m -> compatible(m.getCharacter(), campaign) && owns(m.getCharacter().getOwner(), username));
    }

    /**
     * Checks if a user can view a character with campaign-only visibility.
     *
     * @param c the character to check
     * @param username the username of the user
     * @return true if the user can view the character, false otherwise
     */
    public boolean canViewCampaignOnly(Character c, String username) {
        if (username == null || c.getVisibility() != Character.Visibility.Campaign_Only) {
            return false;
        }
        return memberships.findByCharacter_CharacterIdAndMembershipStatus(c.getCharacterId(), APPROVED)
                .stream().anyMatch(m -> compatible(c, m.getCampaign()) && participant(m.getCampaign(), username));
    }

    /**
     * Retrieves the roster of characters for a campaign that the user can view.
     *
     * @param campaign the campaign to retrieve the roster for
     * @param username the username of the user
     * @return a list of characters the user can view in the campaign
     */
    public List<Character> roster(Campaign campaign, String username) {
        if (!publicCampaign(campaign) && !participant(campaign, username) && !owns(campaign.getOwner(), username)) {
            return List.of();
        }
        List<Character> roster = new ArrayList<>();
        List<CharacterCampaign> approvedMemberships = memberships
                .findByCampaign_CampaignIdAndMembershipStatusOrderByCharacter_CharacterNameAsc(
                        campaign.getCampaignId(), APPROVED);

        for (CharacterCampaign membership : approvedMemberships) {
            Character c = membership.getCharacter();
            if (compatible(c, campaign)
                    && (owns(c.getOwner(), username) || publicCharacter(c) || canViewCampaignOnly(c, username))) {
                roster.add(c);
            }
        }
        return List.copyOf(roster);
    }

    /**
     * Retrieves the active membership of a character for its owner.
     *
     * @param characterId the ID of the character
     * @param username the username of the character owner
     * @return the active CharacterCampaign membership if it exists, null otherwise
     */
    public CharacterCampaign activeMembershipForOwner(Long characterId, String username) {
        if (username == null) {
            return null;
        }
        return memberships.findByCharacter_CharacterIdAndMembershipStatus(characterId, APPROVED)
                .stream().filter(m -> owns(m.getCharacter().getOwner(), username))
                .findFirst().orElse(null);
    }

    /**
     * Checks if a character has an active membership in any campaign.
     *
     * @param characterId the ID of the character
     * @return true if the character has an active membership, false otherwise
     */
    public boolean active(Long characterId) {
        return memberships.existsByCharacter_CharacterIdAndMembershipStatus(characterId, APPROVED);
    }

    /**
     * Checks if a user can apply to a campaign.
     *
     * @param campaign the campaign to check
     * @param username the username of the user
     * @return true if the user can apply to the campaign, false otherwise
     */
    public boolean canApplyToCampaign(Campaign campaign, String username) {
        if (username == null) {
            return false;
        }
        User user = users.findByUsername(username).orElse(null);
        return user != null && user.isEnabled()
                && campaign.isActive() && !campaign.isDeleted() && !campaign.isFlagged()
                && usable(campaign.getGameSystem())
                && (owns(campaign.getOwner(), username) || publicCampaign(campaign));
    }

    /**
     * Checks if a user can apply to a campaign.
     *
     * @param campaign the campaign to check
     * @param username the username of the user
     * @return true if the user can apply to the campaign, false otherwise
     */
    public List<Character> joinCandidates(Campaign campaign, String username) {
        if (!canApplyToCampaign(campaign, username)) {
            return List.of();
        }
        return characters.findByDeletedFalseAndOwnerUsernameOrderByUpdatedAtDesc(username).stream()
                .filter(c -> compatible(c, campaign) && !active(c.getCharacterId()))
                .filter(c -> memberships.findById(new CharacterCampaignId(c.getCharacterId(), campaign.getCampaignId()))
                        .map(m -> m.getMembershipStatus() != PENDING).orElse(true)).toList();
    }

    /**
     * Retrieves characters that can be invited to a campaign by the specified user.
     *
     * @param campaign the campaign to check for invite candidates
     * @param username the username of the campaign owner
     * @return a list of characters that can be invited to the campaign
     */
    public List<Character> inviteCandidates(Campaign campaign, String username) {
        if (!owns(campaign.getOwner(), username)) {
            return List.of();
        }
        Map<Long, Character> candidates = new LinkedHashMap<>();
        characters.findByDeletedFalseAndVisibilityAndFlaggedFalseOrderByUpdatedAtDesc(Character.Visibility.Public)
                .forEach(c -> candidates.put(c.getCharacterId(), c));
        characters.findByDeletedFalseAndOwnerUsernameOrderByUpdatedAtDesc(username)
                .forEach(c -> candidates.put(c.getCharacterId(), c));
        return candidates.values().stream().filter(c -> compatible(c, campaign))
                .filter(c -> owns(c.getOwner(), username) || publicCharacter(c)).filter(c -> !active(c.getCharacterId()))
                .filter(c -> memberships.findById(new CharacterCampaignId(c.getCharacterId(), campaign.getCampaignId()))
                        .map(m -> m.getMembershipStatus() != PENDING).orElse(true)).toList();
    }

    /**
     * Retrieves campaigns that a character can apply to.
     *
     * @param c the character to check for application eligibility
     * @param username the username of the character owner
     * @return a list of campaigns the character can apply to
     */
    public List<Campaign> applicationCandidates(Character c, String username) {
        if (!owns(c.getOwner(), username) || c.getGameSystem() == null || active(c.getCharacterId())) {
            return List.of();
        }
        return campaigns.findByGameSystem_GameSystemId(c.getGameSystem().getGameSystemId()).stream()
                .filter(campaign -> compatible(c, campaign) && (publicCampaign(campaign) || owns(campaign.getOwner(), username)))
                .filter(campaign -> memberships.findById(new CharacterCampaignId(c.getCharacterId(), campaign.getCampaignId()))
                        .map(m -> m.getMembershipStatus() != PENDING).orElse(true)).toList();
    }

    /**
     * Retrieves the membership history of a character for its owner.
     *
     * @param c the character to retrieve history for
     * @param username the username of the character owner
     * @return a list of CharacterCampaign memberships for the character
     */
    public List<CharacterCampaign> history(Character c, String username) {
        if (!owns(c.getOwner(), username)) {
            return List.of();
        }
        return memberships.findByCharacter_CharacterIdOrderByRequestedAtDesc(c.getCharacterId());
    }

    /**
     * Retrieves incoming membership requests for the specified user.
     *
     * @param username the username of the user
     * @return a list of incoming CharacterCampaign requests
     */
    public List<CharacterCampaign> incoming(String username) {
        return memberships.findIncomingRequests(actor(username).getUserId(), PENDING);
    }

    /**
     * Returns the number of pending requests awaiting the user's response.
     *
     * @param username the username of the user
     * @return the count of incoming pending requests
     */
    public long incomingCount(String username) {
        return memberships.countIncomingRequests(actor(username).getUserId(), PENDING);
    }

    /**
     * Returns incoming applications for the specified Campaign owner.
     *
     * @param campaign the campaign to check for incoming applications
     * @param username the username of the campaign owner
     * @return a list of incoming CharacterCampaign applications for the campaign
     */
    public List<CharacterCampaign> campaignIncoming(Campaign campaign, String username) {
        if (!owns(campaign.getOwner(), username)) {
            return List.of();
        }

        return incoming(username).stream()
                .filter(membership -> Objects.equals(
                        membership.getCampaign().getCampaignId(), campaign.getCampaignId()))
                .toList();
    }

    /**
     * Retrieves outgoing membership requests made by the specified user.
     *
     * @param username the username of the user
     * @return a list of outgoing CharacterCampaign requests
     */
    public List<CharacterCampaign> outgoing(String username) {
        return memberships.findByRequestedBy_UserIdAndMembershipStatusOrderByRequestedAtDesc(actor(username).getUserId(), PENDING);
    }
}
