package com.arvioj.myapp.domain.entity.tianguis;

public enum TradeStatus {
    /** Una de las dos partes ya dijo que si; falta la otra. */
    PENDIENTE,
    /** Las dos confirmaron: el cambio se hace en persona. */
    HECHO,
    /** Alguna de las dos se echo para atras. */
    CANCELADO
}
