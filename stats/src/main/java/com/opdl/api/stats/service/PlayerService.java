package com.opdl.api.stats.service;

import com.opdl.api.stats.exception.ResourceNotFoundException;
import com.opdl.api.stats.model.Bar;
import com.opdl.api.stats.model.Player;
import com.opdl.api.stats.model.Team;
import com.opdl.api.stats.repository.TeamRepository;
import com.opdl.api.stats.repository.PlayerRepository;
import com.opdl.api.stats.specification.PlayerSpecifications;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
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
public class PlayerService {

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private TeamRepository teamRepository;

    public List<Player> getquery(Player playerQuery) throws ResourceNotFoundException{
        ArrayList<Player> results = new ArrayList<Player>();

        boolean hasSeasonId = playerQuery.getSeasonId() != 0;
        boolean hasPlayerId = playerQuery.getId() != 0;
        boolean hasTeamId = (playerQuery.getTeam() != null && playerQuery.getTeam().getId() != 0);

        if(hasSeasonId && hasTeamId & hasPlayerId){
            results.add(playerRepository.findByIdAndSeasonIdAndTeam(playerQuery.getSeasonId(), playerQuery.getId(), playerQuery.getTeam())
                    .orElseThrow(() -> new ResourceNotFoundException("Player not exist with id :" + playerQuery.getId()
                            + " and season id : " + playerQuery.getSeasonId()
                            + " and Bar ID id : " + playerQuery.getTeam().getId())));
        } else if(hasTeamId && hasSeasonId){
            results.addAll(playerRepository.findBySeasonIdAndTeam(playerQuery.getSeasonId(), playerQuery.getTeam()).stream().findAny()
                    .orElseThrow(() -> new ResourceNotFoundException("Player not exist with bar id : " + playerQuery.getTeam().getId()
                            + " and season id : " + playerQuery.getSeasonId())));
            results.sort(Comparator
                    .comparingInt((Player player) -> playerRoleOrder(player.getPlayerType()))
                    .thenComparing(Player::getPlayerName,
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        } else if(hasPlayerId && hasSeasonId){
            results.add(playerRepository.findByIdAndSeasonId(playerQuery.getId(), playerQuery.getSeasonId())
                    .orElseThrow(() -> new ResourceNotFoundException("Player not exist with id : " + playerQuery.getTeam().getId()
                            + " and season id : " + playerQuery.getSeasonId())));
        } else if(hasSeasonId){
            results.addAll(playerRepository.findBySeasonId(playerQuery.getSeasonId()).stream().findAny()
                    .orElseThrow(() -> new ResourceNotFoundException("Player not exist with season id : " + playerQuery.getSeasonId())));
        } else if(hasPlayerId){
            results.add(playerRepository.findById(playerQuery.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Player not exist with  id : " + playerQuery.getId())));
        } else {
            // do we want to throw an error or return everything in teh DB. Not wanting to return everything in the DB.
        }
        return results;
    }

    private int playerRoleOrder(String playerType) {
        if ("Captain".equals(playerType)) {
            return 0;
        }
        if ("Co-Captain".equals(playerType)) {
            return 1;
        }
        return 2;
    }

    public List<Player> saveAll(List<Player> players) {
        return playerRepository.saveAll(players);
    }

    @Transactional
    public List<Player> duplicatePlayers(long sourceSeasonId, long targetSeasonId) {
        List<Team> sourceTeams = teamRepository.findBySeasonIdOrderById(sourceSeasonId)
                .orElse(List.of());
        List<Team> targetTeams = teamRepository.findBySeasonIdOrderById(targetSeasonId)
                .orElse(List.of());

        if (targetTeams.isEmpty()) {
            return List.of();
        }

        Map<Long, Team> targetTeamBySourceId = mapTargetTeams(sourceTeams, targetTeams);
        List<Player> sourcePlayers = playerRepository.findBySeasonIdOrderById(sourceSeasonId)
                .orElse(List.of());

        List<Player> duplicatedPlayers = sourcePlayers.stream()
                .filter(player -> player.getTeam() != null
                        && targetTeamBySourceId.containsKey(player.getTeam().getId()))
                .map(player -> copyForSeason(player, targetSeasonId,
                        targetTeamBySourceId.get(player.getTeam().getId())))
                .toList();

        if (duplicatedPlayers.isEmpty()) {
            return List.of();
        }
        return playerRepository.saveAll(duplicatedPlayers);
    }

    private Map<Long, Team> mapTargetTeams(List<Team> sourceTeams, List<Team> targetTeams) {
        Map<Long, Team> targetTeamBySourceId = new HashMap<>();
        Set<Long> assignedTargetTeamIds = new HashSet<>();

        for (Team sourceTeam : sourceTeams) {
            targetTeams.stream()
                    .filter(targetTeam -> !assignedTargetTeamIds.contains(targetTeam.getId()))
                    .filter(targetTeam -> haveSameDetails(sourceTeam, targetTeam))
                    .findFirst()
                    .ifPresent(targetTeam -> {
                        targetTeamBySourceId.put(sourceTeam.getId(), targetTeam);
                        assignedTargetTeamIds.add(targetTeam.getId());
                    });
        }

        return targetTeamBySourceId;
    }

    private boolean haveSameDetails(Team first, Team second) {
        return Objects.equals(first.getTeamName(), second.getTeamName())
                && first.getHomeBar() != null
                && second.getHomeBar() != null
                && haveSameDetails(first.getHomeBar(), second.getHomeBar());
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

    private Player copyForSeason(Player source, long targetSeasonId, Team targetTeam) {
        Player duplicate = new Player();
        duplicate.setSeasonId(targetSeasonId);
        duplicate.setUniversalId(source.getUniversalId());
        duplicate.setPlayerName(source.getPlayerName());
        duplicate.setEmailAddress(source.getEmailAddress());
        duplicate.setPhoneNumber(source.getPhoneNumber());
        duplicate.setPlayerType(source.getPlayerType());
        duplicate.setPlayoffEligible(false);
        duplicate.setTeam(targetTeam);
        return duplicate;
    }

    public List<Player> getPlayerWithQuality(long playerId) throws ResourceNotFoundException{
        List<Player> results = new ArrayList<>();
        Specification<Player> spec = PlayerSpecifications.hasPlayerWithQuality(playerId);
        results = playerRepository.findAll(spec);
        return results;
    }

    public List<Player> getPlayersForTeam(long  teamId) throws ResourceNotFoundException{
        Specification<Player> spec = PlayerSpecifications.belongsToTeam(teamId);
        return new ArrayList<>(playerRepository.findAll(spec));
    }

    public List<Player> getCaptains(long seasonId) throws ResourceNotFoundException{
        Specification<Player> spec = PlayerSpecifications.isSeason(seasonId).and(PlayerSpecifications.isCaptain().or(PlayerSpecifications.isCoCaptain()));
        List<Player> results = new ArrayList<>(playerRepository.findAll(spec));
        results.sort(Comparator.comparing((Player p) -> p.getTeam().getHomeBar().getId())
                .thenComparing(p -> p.getTeam().getTeamName())
                .thenComparing(Player::getPlayerType));

        return results;
    }

}
