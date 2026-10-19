package com.itsm.sistemaventas.security;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.itsm.sistemaventas.security.Action.*;
import static com.itsm.sistemaventas.security.Resource.*;

/**
 * Matriz de permisos de la INTERFAZ (qué se muestra u oculta).
 * Debe coincidir con los GRANT de ss-aiven-users-permissions.sql, que es lo que la BD hace cumplir de verdad.
 */
public final class Permissions {

    private static final Map<Role, Map<Resource, Set<Action>>> MATRIX = new EnumMap<>(Role.class);

    static {
        // ADMIN: todo sobre todo
        for (Resource r : Resource.values()) {
            grant(Role.ADMIN, r, VIEW, CREATE, UPDATE, DELETE);
        }

        // SELLER (Vendedor): consulta clientes, productos y ventas; inserta clientes y ventas; modifica ventas
        grant(Role.SELLER, CUSTOMERS,    VIEW, CREATE);
        grant(Role.SELLER, PRODUCTS,     VIEW);
        grant(Role.SELLER, SALES,        VIEW, CREATE, UPDATE);
        grant(Role.SELLER, SALE_DETAILS, VIEW, CREATE, UPDATE);

        // WAREHOUSE (Almacén): consulta productos y categorías; inserta y modifica productos
        grant(Role.WAREHOUSE, PRODUCTS,   VIEW, CREATE, UPDATE);
        grant(Role.WAREHOUSE, CATEGORIES, VIEW);

        // MANAGER (Gerente): consulta todo (menos usuarios); registra ventas; ajusta ventas y productos
        grant(Role.MANAGER, CATEGORIES,   VIEW);
        grant(Role.MANAGER, CUSTOMERS,    VIEW);
        grant(Role.MANAGER, EMPLOYEES,    VIEW);
        grant(Role.MANAGER, PRODUCTS,     VIEW, UPDATE);
        grant(Role.MANAGER, SALES,        VIEW, CREATE, UPDATE);
        grant(Role.MANAGER, SALE_DETAILS, VIEW, CREATE, UPDATE);

        // VIEWER (Consulta): solo lectura de lo autorizado
        grant(Role.VIEWER, CATEGORIES,   VIEW);
        grant(Role.VIEWER, PRODUCTS,     VIEW);
        grant(Role.VIEWER, CUSTOMERS,    VIEW);
        grant(Role.VIEWER, SALES,        VIEW);
        grant(Role.VIEWER, SALE_DETAILS, VIEW);
    }

    private Permissions() {}

    private static void grant(Role role, Resource res, Action... actions) {
        MATRIX.computeIfAbsent(role, k -> new EnumMap<>(Resource.class))
              .computeIfAbsent(res, k -> EnumSet.noneOf(Action.class))
              .addAll(Set.of(actions));
    }

    public static boolean can(Role role, Resource res, Action action) {
        if (role == null) return false;
        Map<Resource, Set<Action>> byRes = MATRIX.get(role);
        if (byRes == null) return false;
        Set<Action> actions = byRes.get(res);
        return actions != null && actions.contains(action);
    }

    /** ¿Puede entrar al módulo? (basta con poder verlo). */
    public static boolean canAccess(Role role, Resource res) {
        return can(role, res, VIEW);
    }
}
