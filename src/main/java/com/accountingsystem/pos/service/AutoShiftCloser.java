package com.accountingsystem.pos.service;

import com.accountingsystem.integration.scheduler.SystemScheduler;
import com.accountingsystem.pos.IPOSOperations;
import com.accountingsystem.pos.IShiftAutoClose;
import com.accountingsystem.pos.domain.Shift;
import com.accountingsystem.pos.repository.ShiftRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Automated end-of-day shift closer invoked by SystemScheduler via {@link IShiftAutoClose}.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class AutoShiftCloser implements IShiftAutoClose {

    private final ShiftRepository shiftRepository;
    private final IPOSOperations posOperations;

    @Override
    public List<Shift> findOpenShifts() {
        return shiftRepository.findByEndDateTimeIsNull();
    }

    @Override
    public void closeAllShifts(List<Shift> openShifts) {
        if (openShifts == null || openShifts.isEmpty()) {
            return;
        }
        for (Shift shift : openShifts) {
            if (shift.getEndDateTime() == null) {
                posOperations.closeShift(shift.getId(), List.of());
                log.info("AutoShiftCloser forcibly closed shift #{}", shift.getId());
            }
        }
    }
}
