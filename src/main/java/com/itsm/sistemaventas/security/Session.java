package com.itsm.sistemaventas.security;

/**
 * Usuario que inició sesión. Se llena en LoginController al validar las credenciales.
 * El rol también decide con qué usuario de BD se conecta ConexionDB.
 * Los campos son volatile porque las pantallas consultan la BD desde hilos aparte (Task).
 */
public final class Session {

    private static volatile int userId;
    private static volatile int employeeId;
    private static volatile String username;
    private static volatile Role role;

    private Session() {}

    public static void start(int userId, int employeeId, String username, String roleFromDb) {
        Session.userId = userId;
        Session.employeeId = employeeId;
        Session.username = username;
        Session.role = Role.fromDb(roleFromDb);
    }

    public static void end() {
        userId = 0;
        employeeId = 0;
        username = null;
        role = null;
    }

    public static boolean isLoggedIn() { return role != null; }
    public static Role getRole()       { return role; }
    public static String getUsername() { return username; }
    public static int getUserId()      { return userId; }
    public static int getEmployeeId()  { return employeeId; }

    public static boolean can(Resource res, Action action) {
        return Permissions.can(role, res, action);
    }

    public static boolean canAccess(Resource res) {
        return Permissions.canAccess(role, res);
    }
}
