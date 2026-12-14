package com.opdl.api.stats.service;

import com.opdl.api.stats.model.Address;
import com.opdl.api.stats.model.Bar;
import com.opdl.api.stats.model.Player;
import com.opdl.api.stats.model.Team;
import com.opdl.api.stats.repository.PlayerRepository;
import com.opdl.api.stats.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerServiceTest {

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private TeamRepository teamRepository;

    @InjectMocks
    private PlayerService playerService;

    @Test
    void duplicatePlayersUsesTargetTeamAndResetsPlayoffEligibility() {
        Address address = new Address("123 Main St", "Orlando", "FL", "32801", "US");
        Bar sourceBar = new Bar(7, 2025, "The Bar", 8, 4,
                "Owner", "owner@example.com", "555-0100", address);
        Bar targetBar = new Bar(12, 2026, "The Bar", 8, 4,
                "Owner", "owner@example.com", "555-0100", address);
        Team sourceTeam = new Team(3, 2025, "Team A", sourceBar);
        Team targetTeam = new Team(9, 2026, "Team A", targetBar);
        Player sourcePlayer = new Player(5, 2025, "Player A", "player@example.com",
                "555-0101", "Captain", true, sourceTeam);
        sourcePlayer.setUniversalId(100L);

        when(teamRepository.findBySeasonIdOrderById(2025L))
                .thenReturn(Optional.of(List.of(sourceTeam)));
        when(teamRepository.findBySeasonIdOrderById(2026L))
                .thenReturn(Optional.of(List.of(targetTeam)));
        when(playerRepository.findBySeasonIdOrderById(2025L))
                .thenReturn(Optional.of(List.of(sourcePlayer)));
        when(playerRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Player> duplicates = playerService.duplicatePlayers(2025, 2026);

        verify(playerRepository).saveAll(anyList());
        assertEquals(1, duplicates.size());
        Player duplicate = duplicates.get(0);
        assertEquals(0, duplicate.getId());
        assertEquals(2026, duplicate.getSeasonId());
        assertEquals(sourcePlayer.getUniversalId(), duplicate.getUniversalId());
        assertEquals(sourcePlayer.getPlayerName(), duplicate.getPlayerName());
        assertEquals(sourcePlayer.getEmailAddress(), duplicate.getEmailAddress());
        assertEquals(sourcePlayer.getPhoneNumber(), duplicate.getPhoneNumber());
        assertEquals(sourcePlayer.getPlayerType(), duplicate.getPlayerType());
        assertFalse(duplicate.isPlayoffEligible());
        assertEquals(targetTeam.getId(), duplicate.getTeam().getId());
    }

    @Test
    void duplicatePlayersDoesNotSaveWhenTargetSeasonHasNoTeams() {
        when(teamRepository.findBySeasonIdOrderById(2025L)).thenReturn(Optional.empty());
        when(teamRepository.findBySeasonIdOrderById(2026L)).thenReturn(Optional.empty());

        List<Player> duplicates = playerService.duplicatePlayers(2025, 2026);

        assertEquals(List.of(), duplicates);
        verify(playerRepository, never()).saveAll(anyList());
    }

    @Test
    void getPlayersByTeamAndSeasonOrdersCaptainsThenCoCaptainsThenMembers() {
        Team team = new Team(44);
        Player memberZ = new Player(4, 2025, "Zoe Member", null, null, "Member", false, team);
        Player coCaptain = new Player(1, 2025, "Co-Captain", null, null, "Co-Captain", false, team);
        Player captainZ = new Player(2, 2025, "Zoe Captain", null, null, "Captain", false, team);
        Player memberA = new Player(3, 2025, "Alice Member", null, null, "Member", false, team);
        Player captainA = new Player(8, 2025, "Alice Captain", null, null, "Captain", false, team);
        when(playerRepository.findBySeasonIdAndTeam(2025L, team))
                .thenReturn(Optional.of(List.of(memberZ, coCaptain, captainZ, memberA, captainA)));

        Player query = new Player();
        query.setSeasonId(2025);
        query.setTeam(team);
        List<Player> players = playerService.getquery(query);

        assertEquals(List.of(8L, 2L, 1L, 3L, 4L),
                players.stream().map(Player::getId).toList());
    }
}
