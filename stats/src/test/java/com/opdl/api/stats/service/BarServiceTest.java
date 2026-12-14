package com.opdl.api.stats.service;

import com.opdl.api.stats.model.Address;
import com.opdl.api.stats.model.Bar;
import com.opdl.api.stats.repository.BarRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BarServiceTest {

    @Mock
    private BarRepository barRepository;

    @InjectMocks
    private BarService barService;

    @Test
    void duplicateBarsCopiesDetailsForTargetSeasonWithoutReusingIds() {
        Address address = new Address("123 Main St", "Orlando", "FL", "32801", "US");
        Bar source = new Bar(7, 2025, "The Bar", 8, 4,
                "Owner", "owner@example.com", "555-0100", address);
        when(barRepository.findBySeasonIdOrderById(2025L)).thenReturn(Optional.of(List.of(source)));
        when(barRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Bar> duplicates = barService.duplicateBars(2025, 2026);

        verify(barRepository).saveAll(anyList());
        Bar duplicate = duplicates.get(0);
        assertEquals(1, duplicates.size());
        assertEquals(0, duplicate.getId());
        assertEquals(2026, duplicate.getSeasonId());
        assertEquals(source.getBarName(), duplicate.getBarName());
        assertEquals(source.getNumBoards(), duplicate.getNumBoards());
        assertEquals(source.getNumTeams(), duplicate.getNumTeams());
        assertEquals(source.getOwnerName(), duplicate.getOwnerName());
        assertEquals(source.getEmailAddress(), duplicate.getEmailAddress());
        assertEquals(source.getPhoneNumber(), duplicate.getPhoneNumber());
        assertEquals(address, duplicate.getAddress());
        assertNotSame(address, duplicate.getAddress());
    }
}
