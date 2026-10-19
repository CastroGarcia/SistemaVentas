package com.itsm.sistemaventas.security;

import javafx.scene.Node;

/** Ayudas para ocultar controles de JavaFX según el rol de la sesión. */
public final class UiGuard {

    private UiGuard() {}

    /** Muestra el nodo solo si el rol tiene el permiso; si no, lo oculta y libera su espacio. */
    public static void showIf(Node node, Resource res, Action action) {
        showIf(node, Session.can(res, action));
    }

    public static void showIf(Node node, boolean allowed) {
        if (node == null) return;
        node.setVisible(allowed);
        node.setManaged(allowed);
    }

    /** Botones de las pantallas de lista: Nuevo = CREATE, Modificar = UPDATE, Eliminar = DELETE. */
    public static void applyCrud(Resource res, Node newButton, Node editButton, Node deleteButton) {
        showIf(newButton, res, Action.CREATE);
        showIf(editButton, res, Action.UPDATE);
        showIf(deleteButton, res, Action.DELETE);
    }
}
