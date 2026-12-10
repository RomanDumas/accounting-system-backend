package com.accountingsystem.pos;

import java.util.List;

/**
 * Provided interface of POSAndFiscalModule for SystemScheduler (Component Diagram).
 */
public interface IShiftAutoClose {
    List<Shift> findOpenShifts();

    void closeAllShifts(List<Shift> openShifts);
}
