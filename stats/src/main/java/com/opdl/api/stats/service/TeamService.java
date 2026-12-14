package com.opdl.api.stats.service;

import com.opdl.api.stats.exception.ResourceNotFoundException;
import com.opdl.api.stats.model.Bar;
import com.opdl.api.stats.model.Player;
import com.opdl.api.stats.model.Team;
import com.opdl.api.stats.repository.BarRepository;
import com.opdl.api.stats.repository.TeamRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class TeamService {

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private BarRepository barRepository;

    public List<Team> getquery(Team teamQuery) throws ResourceNotFoundException{
        ArrayList<Team> results = new ArrayList<Team>();

        boolean hasSeasonId = teamQuery.getSeasonId() != 0;
        boolean hasTeamId = teamQuery.getId() != 0;
        boolean hasBarId = (teamQuery.getHomeBar() != null && teamQuery.getHomeBar().getId() != 0);

        if(hasSeasonId && hasBarId & hasTeamId){
            results.add(teamRepository.findByIdAndSeasonIdAndHomeBar(teamQuery.getId(), teamQuery.getSeasonId(), teamQuery.getHomeBar())
                    .orElseThrow(() -> new ResourceNotFoundException("Team not exist with id :" + teamQuery.getId()
                            + " and season id : " + teamQuery.getSeasonId()
                            + " and Bar ID id : " + teamQuery.getHomeBar().getId())));
        } else if(hasBarId && hasSeasonId){
            results.addAll(teamRepository.findBySeasonIdAndHomeBarOrderById(teamQuery.getSeasonId(), teamQuery.getHomeBar()).stream().findAny()
                    .orElseThrow(() -> new ResourceNotFoundException("Team not exist with bar id : " + teamQuery.getHomeBar().getId()
                            + " and season id : " + teamQuery.getSeasonId())));
        } else if(hasTeamId && hasSeasonId){
            results.add(teamRepository.findByIdAndSeasonId(teamQuery.getId(), teamQuery.getSeasonId())
                    .orElseThrow(() -> new ResourceNotFoundException("Team not exist with id : " + teamQuery.getHomeBar().getId()
                            + " and season id : " + teamQuery.getSeasonId())));
        } else if(hasSeasonId){
            results.addAll(teamRepository.findBySeasonIdOrderById(teamQuery.getSeasonId()).stream().findAny()
                    .orElseThrow(() -> new ResourceNotFoundException("Team not exist with season id : " + teamQuery.getSeasonId())));
        } else if(hasTeamId){
            results.add(teamRepository.findById(teamQuery.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Team not exist with  id : " + teamQuery.getId())));
        } else {
            // do we want to throw an error or return everything in teh DB. Not wanting to return everything in the DB.
        }

        results.sort(Comparator.comparing((Team t) -> t.getHomeBar().getId())
                .thenComparing(Team::getTeamName));
        return results;
    }

    @Transactional
    public List<Team> duplicateTeams(long sourceSeasonId, long targetSeasonId) {
        List<Bar> sourceBars = barRepository.findBySeasonIdOrderById(sourceSeasonId)
                .orElse(List.of());
        List<Bar> targetBars = barRepository.findBySeasonIdOrderById(targetSeasonId)
                .orElse(List.of());

        if (targetBars.isEmpty()) {
            return List.of();
        }

        Map<Long, Bar> targetBarBySourceId = mapTargetBars(sourceBars, targetBars);
        List<Team> sourceTeams = teamRepository.findBySeasonIdOrderById(sourceSeasonId)
                .orElse(List.of());

        List<Team> duplicatedTeams = sourceTeams.stream()
                .filter(team -> team.getHomeBar() != null
                        && targetBarBySourceId.containsKey(team.getHomeBar().getId()))
                .map(team -> copyForSeason(team, targetSeasonId,
                        targetBarBySourceId.get(team.getHomeBar().getId())))
                .toList();

        if (duplicatedTeams.isEmpty()) {
            return List.of();
        }
        return teamRepository.saveAll(duplicatedTeams);
    }

    private Map<Long, Bar> mapTargetBars(List<Bar> sourceBars, List<Bar> targetBars) {
        Map<Long, Bar> targetBarBySourceId = new HashMap<>();
        Set<Long> assignedTargetBarIds = new HashSet<>();

        for (Bar sourceBar : sourceBars) {
            targetBars.stream()
                    .filter(targetBar -> !assignedTargetBarIds.contains(targetBar.getId()))
                    .filter(targetBar -> haveSameDetails(sourceBar, targetBar))
                    .findFirst()
                    .ifPresent(targetBar -> {
                        targetBarBySourceId.put(sourceBar.getId(), targetBar);
                        assignedTargetBarIds.add(targetBar.getId());
                    });
        }

        return targetBarBySourceId;
    }

    private boolean haveSameDetails(Bar first, Bar second) {
        return Objects.equals(first.getBarName(), second.getBarName())
                && first.getNumBoards() == second.getNumBoards()
                && first.getNumTeams() == second.getNumTeams()
                && Objects.equals(first.getOwnerName(), second.getOwnerName())
                && Objects.equals(first.getEmailAddress(), second.getEmailAddress())
                && Objects.equals(first.getPhoneNumber(), second.getPhoneNumber())
                && Objects.equals(first.getAddress(), second.getAddress());
    }

    private Team copyForSeason(Team source, long targetSeasonId, Bar targetBar) {
        Team duplicate = new Team();
        duplicate.setSeasonId(targetSeasonId);
        duplicate.setTeamName(source.getTeamName());
        duplicate.setHomeBar(targetBar);
        return duplicate;
    }
}
