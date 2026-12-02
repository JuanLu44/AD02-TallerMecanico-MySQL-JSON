package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.iesalandalus.programacion.tallermecanico.modelo.TallerMecanicoExcepcion;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Cliente;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Mecanico;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Revision;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.TipoTrabajo;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Trabajo;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Vehiculo;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.ITrabajos;

/**
 * Gestiona la persistencia de los trabajos mediante una conexión JDBC con MySQL.
 */
public class Trabajos implements ITrabajos {

    private static Trabajos instancia;

    private Connection conexion;

    // Datos de conexión con la base de datos.
    private static final String URL =
            "jdbc:mysql://taller-mecanico.cbom8s2kmcbt.us-east-1.rds.amazonaws.com:3306/tallerMecanico?sslMode=REQUIRED";

    private static final String USUARIO = "admin";
    private static final String CONTRASENA = "INTRODUCIR_CONTRASEÑA_ACTUAL";

    /**
     * Constructor privado para aplicar el patrón Singleton.
     */
    private Trabajos() {
    }

    /**
     * Devuelve la única instancia de la clase.
     *
     * @return instancia de Trabajos.
     */
    static Trabajos getInstancia() {
        if (instancia == null) {
            instancia = new Trabajos();
        }

        return instancia;
    }

    /**
     * Establece la conexión con la base de datos.
     */
    @Override
    public void comenzar() {
        try {
            conexion = DriverManager.getConnection(URL, USUARIO, CONTRASENA);
            System.out.println("Conexión con MySQL establecida.");
        } catch (SQLException e) {
            conexion = null;
            throw new IllegalStateException(
                    "Error al conectar con MySQL. --> " + e.getMessage(), e);
        }
    }

    /**
     * Cierra la conexión con la base de datos.
     */
    @Override
    public void terminar() {
        try {
            if (conexion != null) {
                conexion.close();
                conexion = null;
                System.out.println("Conexión con MySQL cerrada.");
            }
        } catch (SQLException e) {
            System.out.printf(
                    "Error al cerrar la conexión. --> %s%n",
                    e.getMessage());
        }
    }

    /**
     * Recupera todos los trabajos almacenados en la base de datos.
     *
     * @return lista de trabajos recuperados.
     */
    @Override
    public List<Trabajo> get() {
        List<Trabajo> trabajos = new ArrayList<>();

        String consulta = """
                SELECT t.cliente, t.vehiculo, t.fechaInicio, t.fechaFin,
                       t.tipo, t.horas, t.precioMaterial,
                       c.nombre, c.dni, c.telefono,
                       v.marca, v.modelo, v.matricula
                FROM trabajos t
                INNER JOIN clientes c ON t.cliente = c.dni
                INNER JOIN vehiculos v ON t.vehiculo = v.matricula
                """;

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultado = sentencia.executeQuery()) {

            while (resultado.next()) {
                try {
                    Cliente cliente = new Cliente(
                            resultado.getString("nombre"),
                            resultado.getString("dni"),
                            resultado.getString("telefono"));

                    Vehiculo vehiculo = new Vehiculo(
                            resultado.getString("marca"),
                            resultado.getString("modelo"),
                            resultado.getString("matricula"));

                    LocalDate fechaInicio =
                            resultado.getDate("fechaInicio").toLocalDate();

                    Date fechaFinSql = resultado.getDate("fechaFin");
                    LocalDate fechaFin = fechaFinSql == null
                            ? null
                            : fechaFinSql.toLocalDate();

                    String tipo = resultado.getString("tipo");
                    int horas = resultado.getInt("horas");
                    float precioMaterial = resultado.getFloat("precioMaterial");

                    Trabajo trabajo;

                    if ("Mecánico".equals(tipo)) {
                        Mecanico mecanico =
                                new Mecanico(cliente, vehiculo, fechaInicio);

                        if (horas > 0) {
                            mecanico.anadirHoras(horas);
                        }

                        if (precioMaterial > 0) {
                            mecanico.anadirPrecioMaterial(precioMaterial);
                        }

                        trabajo = mecanico;

                    } else if ("Revisión".equals(tipo)) {
                        Revision revision =
                                new Revision(cliente, vehiculo, fechaInicio);

                        if (horas > 0) {
                            revision.anadirHoras(horas);
                        }

                        trabajo = revision;

                    } else {
                        throw new IllegalArgumentException(
                                "El tipo de trabajo almacenado no es válido: " + tipo);
                    }

                    if (fechaFin != null) {
                        trabajo.cerrar(fechaFin);
                    }

                    trabajos.add(trabajo);

                } catch (TallerMecanicoExcepcion
                         | IllegalArgumentException
                         | NullPointerException e) {
                    throw new IllegalStateException(
                            "Error al recuperar un trabajo de MySQL. --> "
                                    + e.getMessage(), e);
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error al obtener los trabajos de MySQL. --> "
                            + e.getMessage(), e);
        }

        return trabajos;
    }

    /**
     * Recupera los trabajos asociados a un cliente.
     *
     * @param cliente cliente cuyos trabajos se quieren consultar.
     * @return lista de trabajos del cliente.
     */
    @Override
    public List<Trabajo> get(Cliente cliente) {
        Objects.requireNonNull(
                cliente,
                "No se pueden obtener los trabajos de un cliente nulo.");

        List<Trabajo> trabajosCliente = new ArrayList<>();

        for (Trabajo trabajo : get()) {
            if (trabajo.getCliente().equals(cliente)) {
                trabajosCliente.add(trabajo);
            }
        }

        return trabajosCliente;
    }

    /**
     * Recupera los trabajos asociados a un vehículo.
     *
     * @param vehiculo vehículo cuyos trabajos se quieren consultar.
     * @return lista de trabajos del vehículo.
     */
    @Override
    public List<Trabajo> get(Vehiculo vehiculo) {
        Objects.requireNonNull(
                vehiculo,
                "No se pueden obtener los trabajos de un vehículo nulo.");

        List<Trabajo> trabajosVehiculo = new ArrayList<>();

        for (Trabajo trabajo : get()) {
            if (trabajo.getVehiculo().equals(vehiculo)) {
                trabajosVehiculo.add(trabajo);
            }
        }

        return trabajosVehiculo;
    }

    /**
     * Obtiene las estadísticas de los trabajos iniciados durante un mes.
     *
     * @param mes fecha perteneciente al mes que se quiere consultar.
     * @return mapa con el número de trabajos de cada tipo.
     */
    @Override
    public Map<TipoTrabajo, Integer> getEstadisticasMensuales(LocalDate mes) {
        Objects.requireNonNull(mes, "El mes no puede ser nulo.");

        Map<TipoTrabajo, Integer> estadisticas = inicializarEstadisticas();

        for (Trabajo trabajo : get()) {
            LocalDate fechaInicio = trabajo.getFechaInicio();

            if (fechaInicio.getMonthValue() == mes.getMonthValue()
                    && fechaInicio.getYear() == mes.getYear()) {

                TipoTrabajo tipoTrabajo = TipoTrabajo.get(trabajo);

                estadisticas.put(
                        tipoTrabajo,
                        estadisticas.get(tipoTrabajo) + 1);
            }
        }

        return estadisticas;
    }

    /**
     * Inicializa a cero el contador de cada tipo de trabajo.
     *
     * @return mapa inicializado con todos los tipos de trabajo.
     */
    private Map<TipoTrabajo, Integer> inicializarEstadisticas() {
        Map<TipoTrabajo, Integer> estadisticas =
                new EnumMap<>(TipoTrabajo.class);

        for (TipoTrabajo tipoTrabajo : TipoTrabajo.values()) {
            estadisticas.put(tipoTrabajo, 0);
        }

        return estadisticas;
    }

    /**
     * Inserta un nuevo trabajo en la base de datos.
     *
     * @param trabajo trabajo que se quiere insertar.
     * @throws TallerMecanicoExcepcion si el trabajo no puede insertarse.
     */
    @Override
    public void insertar(Trabajo trabajo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(
                trabajo,
                "No se puede insertar un trabajo nulo.");

        comprobarTrabajo(
                get(),
                trabajo.getCliente(),
                trabajo.getVehiculo(),
                trabajo.getFechaInicio());

        String consulta = """
                INSERT INTO trabajos
                (cliente, vehiculo, fechaInicio, fechaFin, tipo, horas, precioMaterial)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, trabajo.getCliente().getDni());
            sentencia.setString(2, trabajo.getVehiculo().matricula());
            sentencia.setDate(3, Date.valueOf(trabajo.getFechaInicio()));

            if (trabajo.getFechaFin() != null) {
                sentencia.setDate(4, Date.valueOf(trabajo.getFechaFin()));
            } else {
                sentencia.setNull(4, Types.DATE);
            }

            if (trabajo instanceof Mecanico) {
                sentencia.setString(5, "Mecánico");
            } else if (trabajo instanceof Revision) {
                sentencia.setString(5, "Revisión");
            } else {
                throw new TallerMecanicoExcepcion(
                        "El tipo de trabajo no es válido.");
            }

            sentencia.setInt(6, trabajo.getHoras());

            if (trabajo instanceof Mecanico mecanico) {
                sentencia.setFloat(7, mecanico.getPrecioMaterial());
            } else {
                sentencia.setNull(7, Types.FLOAT);
            }

            int filasInsertadas = sentencia.executeUpdate();

            if (filasInsertadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido insertar el trabajo.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al insertar el trabajo en MySQL. --> "
                            + e.getMessage());
        }
    }

    /**
     * Comprueba que el cliente y el vehículo puedan iniciar un nuevo trabajo.
     *
     * No permite trabajos simultáneos ni fechas que se solapen con trabajos
     * anteriores del mismo cliente o vehículo.
     *
     * @param trabajos trabajos existentes.
     * @param cliente cliente del nuevo trabajo.
     * @param vehiculo vehículo del nuevo trabajo.
     * @param fechaInicio fecha de inicio del nuevo trabajo.
     * @throws TallerMecanicoExcepcion si existe algún conflicto.
     */
    private void comprobarTrabajo(
            List<Trabajo> trabajos,
            Cliente cliente,
            Vehiculo vehiculo,
            LocalDate fechaInicio) throws TallerMecanicoExcepcion {

        for (Trabajo trabajo : trabajos) {
            if (!trabajo.estaCerrado()) {

                if (trabajo.getCliente().equals(cliente)) {
                    throw new TallerMecanicoExcepcion(
                            "El cliente tiene otro trabajo en curso.");
                } else if (trabajo.getVehiculo().equals(vehiculo)) {
                    throw new TallerMecanicoExcepcion(
                            "El vehículo está actualmente en el taller.");
                }

            } else {
                if (trabajo.getCliente().equals(cliente)
                        && !fechaInicio.isAfter(trabajo.getFechaFin())) {

                    throw new TallerMecanicoExcepcion(
                            "El cliente tiene otro trabajo posterior.");

                } else if (trabajo.getVehiculo().equals(vehiculo)
                        && !fechaInicio.isAfter(trabajo.getFechaFin())) {

                    throw new TallerMecanicoExcepcion(
                            "El vehículo tiene otro trabajo posterior.");
                }
            }
        }
    }

    /**
     * Añade horas a un trabajo que todavía está abierto.
     *
     * @param trabajo trabajo al que se quieren añadir horas.
     * @param horas número de horas que se quieren añadir.
     * @return trabajo actualizado.
     * @throws TallerMecanicoExcepcion si no se puede actualizar.
     */

    @Override
    public Trabajo anadirHoras(Trabajo trabajo, int horas)
            throws TallerMecanicoExcepcion {

        Objects.requireNonNull(
                trabajo,
                "No puedo añadir horas a un trabajo nulo.");

        Trabajo trabajoEncontrado = getTrabajoAbierto(trabajo);
        Trabajo trabajoActualizado = copiarTrabajo(trabajoEncontrado);

        // Se aplican las validaciones sobre la copia, no sobre el original.
        trabajoActualizado.anadirHoras(horas);

        String consulta = """
            UPDATE trabajos
            SET horas = ?
            WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?
            """;

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setInt(1, trabajoActualizado.getHoras());
            sentencia.setString(2, trabajoActualizado.getCliente().getDni());
            sentencia.setString(3, trabajoActualizado.getVehiculo().matricula());
            sentencia.setDate(4, Date.valueOf(trabajoActualizado.getFechaInicio()));

            int filasActualizadas = sentencia.executeUpdate();

            if (filasActualizadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se han podido actualizar las horas del trabajo.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al añadir horas al trabajo. --> " + e.getMessage());
        }

        return trabajoActualizado;
    }


    /**
     * Busca un trabajo abierto utilizando su identidad completa.
     *
     * @param trabajo trabajo cuyos datos se utilizan para buscarlo.
     * @return trabajo abierto encontrado.
     * @throws TallerMecanicoExcepcion si no existe un trabajo abierto con esos datos.
     */
    private Trabajo getTrabajoAbierto(Trabajo trabajo)
            throws TallerMecanicoExcepcion {

        Objects.requireNonNull(
                trabajo,
                "No puedo operar sobre un trabajo nulo.");

        for (Trabajo trabajoEncontrado : get()) {
            if (trabajoEncontrado.getCliente().equals(trabajo.getCliente())
                    && trabajoEncontrado.getVehiculo().equals(trabajo.getVehiculo())
                    && trabajoEncontrado.getFechaInicio().equals(trabajo.getFechaInicio())
                    && !trabajoEncontrado.estaCerrado()) {

                return trabajoEncontrado;
            }
        }

        throw new TallerMecanicoExcepcion(
                "No existe ningún trabajo abierto con esos datos.");
    }


    /**
     * Crea una copia de un trabajo conservando sus datos actuales.
     *
     * @param trabajo trabajo que se quiere copiar.
     * @return copia del trabajo.
     * @throws TallerMecanicoExcepcion si no se puede crear la copia.
     */
    private Trabajo copiarTrabajo(Trabajo trabajo)
            throws TallerMecanicoExcepcion {

        Trabajo copia;

        if (trabajo instanceof Mecanico mecanico) {
            Mecanico copiaMecanico = new Mecanico(
                    trabajo.getCliente(),
                    trabajo.getVehiculo(),
                    trabajo.getFechaInicio());

            if (trabajo.getHoras() > 0) {
                copiaMecanico.anadirHoras(trabajo.getHoras());
            }

            if (mecanico.getPrecioMaterial() > 0) {
                copiaMecanico.anadirPrecioMaterial(
                        mecanico.getPrecioMaterial());
            }

            copia = copiaMecanico;

        } else if (trabajo instanceof Revision) {
            Revision copiaRevision = new Revision(
                    trabajo.getCliente(),
                    trabajo.getVehiculo(),
                    trabajo.getFechaInicio());

            if (trabajo.getHoras() > 0) {
                copiaRevision.anadirHoras(trabajo.getHoras());
            }

            copia = copiaRevision;

        } else {
            throw new TallerMecanicoExcepcion(
                    "El tipo de trabajo no es válido.");
        }

        return copia;
    }


    /**
     * Añade el precio del material a un trabajo mecánico abierto.
     *
     * @param trabajo trabajo al que se quiere añadir el precio.
     * @param precioMaterial importe del material.
     * @return trabajo actualizado.
     * @throws TallerMecanicoExcepcion si no se puede actualizar.
     */

    @Override
    public Trabajo anadirPrecioMaterial(Trabajo trabajo, float precioMaterial)
            throws TallerMecanicoExcepcion {

        Objects.requireNonNull(
                trabajo,
                "No puedo añadir precio del material a un trabajo nulo.");

        Trabajo trabajoEncontrado = getTrabajoAbierto(trabajo);

        if (!(trabajoEncontrado instanceof Mecanico)) {
            throw new TallerMecanicoExcepcion(
                    "No se puede añadir precio al material para este tipo de trabajos.");
        }

        Mecanico trabajoActualizado = (Mecanico) copiarTrabajo(trabajoEncontrado);

        // Se aplican las validaciones sobre la copia.
        trabajoActualizado.anadirPrecioMaterial(precioMaterial);

        String consulta = """
            UPDATE trabajos
            SET precioMaterial = ?
            WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?
            """;

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setFloat(1, trabajoActualizado.getPrecioMaterial());
            sentencia.setString(2, trabajoActualizado.getCliente().getDni());
            sentencia.setString(3, trabajoActualizado.getVehiculo().matricula());
            sentencia.setDate(4, Date.valueOf(trabajoActualizado.getFechaInicio()));

            int filasActualizadas = sentencia.executeUpdate();

            if (filasActualizadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido actualizar el precio del material.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al actualizar el precio del material. --> "
                            + e.getMessage());
        }

        return trabajoActualizado;
    }


    /**
     * Cierra un trabajo abierto y establece su fecha de finalización.
     *
     * @param trabajo trabajo que se quiere cerrar.
     * @param fechaFin fecha de finalización.
     * @return trabajo cerrado.
     * @throws TallerMecanicoExcepcion si no se puede cerrar el trabajo.
     */

    @Override
    public Trabajo cerrar(Trabajo trabajo, LocalDate fechaFin)
            throws TallerMecanicoExcepcion {

        Objects.requireNonNull(
                trabajo,
                "No puedo cerrar un trabajo nulo.");

        Objects.requireNonNull(
                fechaFin,
                "La fecha de finalización no puede ser nula.");

        Trabajo trabajoEncontrado = getTrabajoAbierto(trabajo);
        Trabajo trabajoActualizado = copiarTrabajo(trabajoEncontrado);

        // Se valida el cierre sobre la copia.
        trabajoActualizado.cerrar(fechaFin);

        String consulta = """
            UPDATE trabajos
            SET fechaFin = ?
            WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?
            """;

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setDate(1, Date.valueOf(fechaFin));
            sentencia.setString(2, trabajoActualizado.getCliente().getDni());
            sentencia.setString(3, trabajoActualizado.getVehiculo().matricula());
            sentencia.setDate(4, Date.valueOf(trabajoActualizado.getFechaInicio()));

            int filasActualizadas = sentencia.executeUpdate();

            if (filasActualizadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido cerrar el trabajo.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al cerrar el trabajo. --> " + e.getMessage());
        }

        return trabajoActualizado;
    }


    /**
     * Busca un trabajo en la base de datos.
     *
     * @param trabajo trabajo que se quiere buscar.
     * @return trabajo encontrado o null si no existe.
     */
    @Override
    public Trabajo buscar(Trabajo trabajo) {
        Objects.requireNonNull(
                trabajo,
                "No se puede buscar un trabajo nulo.");

        for (Trabajo trabajoEncontrado : get()) {
            if (trabajoEncontrado.equals(trabajo)) {
                return trabajoEncontrado;
            }
        }

        return null;
    }

    /**
     * Elimina un trabajo de la base de datos.
     *
     * @param trabajo trabajo que se quiere eliminar.
     * @throws TallerMecanicoExcepcion si el trabajo no existe o no puede borrarse.
     */
    @Override
    public void borrar(Trabajo trabajo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(
                trabajo,
                "No se puede borrar un trabajo nulo.");

        Trabajo trabajoEncontrado = buscar(trabajo);

        if (trabajoEncontrado == null) {
            throw new TallerMecanicoExcepcion(
                    "No existe ningún trabajo igual.");
        }

        String consulta = """
                DELETE FROM trabajos
                WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?
                """;

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, trabajoEncontrado.getCliente().getDni());
            sentencia.setString(2, trabajoEncontrado.getVehiculo().matricula());
            sentencia.setDate(3, Date.valueOf(trabajoEncontrado.getFechaInicio()));

            int filasEliminadas = sentencia.executeUpdate();

            if (filasEliminadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido eliminar el trabajo.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al borrar el trabajo. --> " + e.getMessage());
        }
    }
}