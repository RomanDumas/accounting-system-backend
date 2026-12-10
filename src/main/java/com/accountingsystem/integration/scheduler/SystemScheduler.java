package com.accountingsystem.integration.scheduler;

import com.accountingsystem.pos.IShiftAutoClose;
import com.accountingsystem.pos.domain.Shift;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Background OS-level scheduler (Deployment Diagram) invoking IShiftAutoClose at end of day.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SystemScheduler {

    private final IShiftAutoClose shiftAutoClose;

    @Scheduled(cron = "${accounting.scheduler.auto-close-cron:0 59 23 * * *}")
    public void autoCloseOpenShifts() {
        List<Shift> openShifts = shiftAutoClose.findOpenShifts();
        if (openShifts.isEmpty()) {
            log.debug("SystemScheduler: no open shifts to close");
            return;
        }
        log.info("SystemScheduler: closing {} open shift(s)", openShifts.size());
        shiftAutoClose.closeAllShifts(openShifts);
    }
}
