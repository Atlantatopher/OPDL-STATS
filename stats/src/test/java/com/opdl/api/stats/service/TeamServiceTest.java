package com.opdl.api.stats.service;

import com.opdl.api.stats.model.Address;
import com.opdl.api.stats.model.Bar;
import com.opdl.api.stats.model.Team;
import com.opdl.api.stats.repository.BarRepository;
import com.opdl.api.stats.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamServiceTest {

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private BarRepository barRepository;

    @InjectMocks
    private TeamService teamService;

    @Test
    void duplicateTeamsUsesMatchingTargetSeasonBars() {
        Address address = new Address("123 Main St", "Orlando", "FL", "32801", "US");
        Bar sourceBar = new Bar(7, 2025, "The Bar", 8, 4,
                "Owner", "owner@example.com", "555-0100", address);
        Bar targetBar = new Bar(12, 2026, "The Bar", 8, 4,
                "Owner", "owner@example.com", "555-0100", address);
        Team sourceTeam = new Team(3, 2025, "Team A", sourceBar);

        when(barRepository.findBySeasonIdOrderById(2025L))
                .thenReturn(Optional.of(List.of(sourceBar)));
        when(barRepository.findBySeasonIdOrderById(2026L))
                .thenReturn(Optional.of(List.of(targetBar)));
        when(teamRepository.findBySeasonIdOrderById(2025L))
                .thenReturn(Optional.of(List.of(sourceTeam)));
        when(teamRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Team> duplicates = teamService.duplicateTeams(2025, 2026);

        verify(teamRepository).saveAll(anyList());
        assertEquals(1, duplicates.size());
        assertEquals(0, duplicates.get(0).getId());
        assertEquals(2026, duplicates.get(0).getSeasonId());
        assertEquals("Team A", duplicates.get(0).getTeamName());
        assertEquals(targetBar.getId(), duplicates.get(0).getHomeBar().getId());
    }

    @Test
    void duplicateTeamsDoesNotSaveWhenTargetSeasonHasNoBars() {
        when(barRepository.findBySeasonIdOrderById(2025L)).thenReturn(Optional.empty());
        when(barRepository.findBySeasonIdOrderById(2026L)).thenReturn(Optional.empty());

        List<Team> duplicates = teamService.duplicateTeams(2025, 2026);

        assertEquals(List.of(), duplicates);
        verify(teamRepository, never()).saveAll(anyList());
    }

    @Test
    void duplicateTeamsSkipsTeamsWithoutMatchingTargetBar() {
        Bar sourceBar = new Bar(7, 2025, "The Bar", 8, 4,
                "Owner", "owner@example.com", "555-0100", null);
        Bar unrelatedTargetBar = new Bar(12, 2026, "Different Bar", 8, 4,
                "Owner", "owner@example.com", "555-0100", null);
        Team sourceTeam = new Team(3, 2025, "Team A", sourceBar);

        when(barRepository.findBySeasonIdOrderById(2025L))
                .thenReturn(Optional.of(List.of(sourceBar)));
        when(barRepository.findBySeasonIdOrderById(2026L))
                .thenReturn(Optional.of(List.of(unrelatedTargetBar)));
        when(teamRepository.findBySeasonIdOrderById(2025L))
                .thenReturn(Optional.of(List.of(sourceTeam)));

        List<Team> duplicates = teamService.duplicateTeams(2025, 2026);

        assertEquals(List.of(), duplicates);
        verify(teamRepository, never()).saveAll(anyList());
    }
}
