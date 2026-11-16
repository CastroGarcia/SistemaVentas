<div align="center">

# 🛒 Sistema de Ventas · JJGO Gestión Comercial

**Aplicación de escritorio para administrar inventario, clientes y ventas, con control de acceso por roles y ventas transaccionales.**

![Java](https://img.shields.io/badge/Java-22-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![JavaFX](https://img.shields.io/badge/JavaFX-21-4f46e5?style=for-the-badge)
![MySQL](https://img.shields.io/badge/MySQL-Aiven-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-Wrapper-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)

<br><br>

<img src="src/main/resources/com/itsm/sistemaventas/images/login_screenshot.png" alt="Pantalla de inicio de sesión" width="800">

</div>

---

## 📖 Descripción

**Sistema de Ventas** es una aplicación de escritorio desarrollada con **JavaFX** y **MySQL** (alojado en **Aiven**). Permite registrar ventas con un carrito de compras, controlar el inventario automáticamente y administrar productos, categorías, clientes, empleados y usuarios, mostrando a cada persona solo lo que su rol le permite.

## ✨ Características

- 🔐 **Inicio de sesión seguro**: contraseñas cifradas con **BCrypt**.
- 👥 **Roles y permisos**: administrador, vendedor, almacén, gerente y consulta. Cada rol se conecta a la BD con **su propio usuario de MySQL**, así que la base de datos rechaza lo que el rol no puede hacer aunque la interfaz fallara.
- 🛍️ **Pantalla Vender con carrito**: búsqueda por código o nombre, control de cantidades, total, forma de pago y cálculo de cambio.
- 🔄 **Ventas transaccionales**: la venta y todos sus productos se guardan en una sola transacción (`COMMIT` si todo sale bien, `ROLLBACK` si algo falla). Una venta fallida nunca deja el inventario a medias.
- 📦 **Inventario automático**: triggers en la BD validan y descuentan el stock, recalculan el total y devuelven el stock al cancelar una venta.
- 📝 **Bitácora de actividad**: cada alta, cambio o baja queda registrada con el usuario de la aplicación que la hizo.
- 🧾 **Módulos CRUD**: productos, categorías, clientes, empleados, usuarios, ventas y detalle de venta.

## 🧰 Tecnologías

| Tecnología | Uso |
|---|---|
| Java 22 | Lenguaje |
| JavaFX 21 (FXML + CSS) | Interfaz gráfica |
| MySQL en Aiven | Base de datos (conexión con SSL obligatorio) |
| MySQL Connector/J 8.3 | Conexión JDBC |
| jBCrypt 0.4 | Cifrado de contraseñas |
| Maven (wrapper incluido) | Compilación y ejecución |

## 🔑 Roles y permisos

| Rol | Qué puede hacer |
|---|---|
| **Administrador** | Todo en todos los módulos |
| **Vendedor** | Vender; consultar productos, clientes y ventas; registrar clientes; modificar ventas |
| **Almacén** | Consultar categorías; consultar, registrar y modificar productos |
| **Gerente** | Consultar todo (menos usuarios); vender; modificar ventas y productos |
| **Consulta** | Solo lectura de categorías, productos, clientes y ventas |

> La interfaz oculta lo que no corresponde, pero lo que realmente lo hace cumplir son los permisos (`GRANT`) de cada usuario de MySQL.

## 🧮 Cómo funciona una venta

1. El vendedor elige un **cliente** y va agregando productos al **carrito** (solo en memoria; no se toca la BD).
2. El sistema impide agregar más piezas que el stock disponible.
3. Al pulsar **Cobrar**, `SalesDAO.registerSaleWithDetails()` abre **una transacción**:
   1. Inserta la venta en `sales`.
   2. Inserta cada renglón en `sale_details`; los triggers validan el stock, lo descuentan y recalculan el total.
   3. Si todo salió bien → **`COMMIT`**.
   4. Si algo falla (por ejemplo, stock insuficiente) → **`ROLLBACK`**: no queda ni la venta, ni los detalles, ni descuentos de inventario.

## 🗄️ Base de datos

```mermaid
erDiagram
    categories ||--o{ products : clasifica
    customers  ||--o{ sales : compra
    employees  ||--o{ sales : atiende
    employees  ||--o| users : tiene
    sales      ||--|{ sale_details : contiene
    products   ||--o{ sale_details : aparece_en
```

| Triggers | Función |
|---|---|
| `trg_sale_details_bi` | Valida que haya stock antes de insertar un renglón |
| `trg_sale_details_ai / au / ad` | Descuentan, ajustan o devuelven stock y recalculan el total de la venta |
| `trg_sales_au_cancel` | Devuelve el stock cuando una venta pasa a `cancelled` |
| `trg_activity_logs_*` | Registran INSERT / UPDATE / DELETE de cada tabla en `activity_logs` |

## 🚀 Instalación y ejecución

### Requisitos

- **JDK 22**
- Una base de datos **MySQL** (el proyecto está configurado para Aiven) y un cliente como **MySQL Workbench**
- Maven no es necesario instalarlo: el proyecto incluye el wrapper (`mvnw`)

### 1. Crear la base de datos

Ejecuta los scripts SQL **en este orden** con un usuario administrador de MySQL:

| Orden | Script | Qué hace |
|---|---|---|
| 1 | `ss-scheme-2.sql` | Crea la base `sales_system`, las tablas y los triggers de inventario |
| 2 | `ss-activity-logs.sql` | Crea la bitácora `activity_logs` y sus triggers |
| 3 | `ss-aiven-users-permissions.sql` | Crea los usuarios de BD por rol y sus permisos |
| 4 | `ss-data-2.sql` | Carga datos de ejemplo (categorías, productos, clientes, empleados, usuarios y ventas) |

> ⚠️ En el script 3, **cambia las contraseñas** por las tuyas antes de ejecutarlo.

### 2. Configurar la conexión

Copia `src/main/resources/db.properties.example` como `src/main/resources/db.properties` y llena el host, el puerto y las contraseñas de cada perfil (`login`, `admin`, `seller`, `warehouse`, `manager`, `viewer`).

> 🔒 `db.properties` contiene credenciales: **nunca lo subas al repositorio** (debe estar en `.gitignore`).

### 3. Cifrar las contraseñas de los usuarios de ejemplo

Los usuarios del script de datos se crean con contraseña en texto plano y el login solo acepta contraseñas cifradas. Ejecuta **una sola vez** la clase `com.itsm.sistemaventas.tools.PasswordMigration`:

1. Sin argumentos: solo muestra qué usuarios cambiarían.
2. Con el argumento `--apply`: cifra las contraseñas con BCrypt (todo o nada, en una sola transacción).

### 4. Ejecutar la aplicación

```bash
# Linux / macOS
./mvnw clean javafx:run

# Windows
mvnw.cmd clean javafx:run
```

Para comprobar que las credenciales de todos los perfiles funcionan, ejecuta la clase `com.itsm.sistemaventas.database.ConexionDB` (su `main` prueba cada perfil).

## 👤 Usuarios de ejemplo

| Usuario | Rol |
|---|---|
| `admin_jsanchez` | Administrador |
| `seller_mlopez` · `seller_pmartinez` | Vendedor |
| `wh_rperez` | Almacén |
| `mgr_cruiz` | Gerente |
| `view_agomez` | Consulta |

Las contraseñas iniciales están en el script `ss-data-2.sql` (cámbialas después de la migración).

## 📁 Estructura del proyecto

```text
SistemaVentas/
├── pom.xml
├── mvnw / mvnw.cmd
└── src/main/
    ├── java/com/itsm/sistemaventas/
    │   ├── MainApp.java · Launcher.java
    │   ├── controller/     # Controladores JavaFX (Login, Main, Sell, Sales, Products...)
    │   ├── DAO/            # Acceso a datos con JDBC (SalesDAO, ProductsDAO...)
    │   ├── model/          # Entidades (Sales, SaleDetails, Products...)
    │   ├── database/       # ConexionDB: conexión por rol
    │   ├── security/       # Sesión, roles, permisos y BCrypt
    │   └── tools/          # PasswordMigration
    └── resources/
        ├── db.properties.example
        └── com/itsm/sistemaventas/
            ├── view/       # Pantallas FXML
            ├── css/        # Estilos
            └── images/
```

## 🛣️ Próximamente

- Manejo completo de los estados de pago de una venta (pendiente, pagada, cancelada).

## 👨‍💻 Autor

Desarrollado por **EL REGRESO DEL TEAM INFERNO** · [@CastroGarcia](https://github.com/CastroGarcia) · [@DiegoGo789](https://github.com/DiegoGo789) · [@castillomata24124-web](https://github.com/castillomata24124-web)

Proyecto con fines académicos.
