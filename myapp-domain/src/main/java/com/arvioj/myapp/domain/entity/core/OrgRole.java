package com.arvioj.myapp.domain.entity.core;

/**
 * Quien puede ver/editar un closet compartido. Tres niveles fijos en vez
 * de permisos por accion: un closet no da para mas, y asi nadie tiene que
 * adivinar que puede hacer cada rol.
 */
public enum OrgRole {
    OWNER,
    EDITOR,
    VIEWER
}
