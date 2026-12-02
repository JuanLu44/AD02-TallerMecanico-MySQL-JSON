package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.iesalandalus.programacion.tallermecanico.modelo.TallerMecanicoExcepcion;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Vehiculo;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.IVehiculos;

/**
 * Gestiona la persistencia de los vehículos mediante una conexión JDBC con MySQL.
 */
public class Vehiculos implements IVehiculos {

    private static Vehiculos instancia;

    private Connection conexion;

    // Datos de conexión con la base de datos.
    private static final String URL =
            "jdbc:mysql://taller-mecanico.cbom8s2kmcbt.us-east-1.rds.amazonaws.com:3306/tallerMecanico?sslMode=REQUIRED";

    private static final String USUARIO = "admin";
    private static final String CONTRASENA = "INTRODUCIR_CONTRASEÑA_ACTUAL";

    /**
     * Constructor privado para aplicar el patrón Singleton.
     */
    private Vehiculos() {
    }

    /**
     * Devuelve la única instancia de la clase.
     *
     * @return instancia de Vehiculos.
     */
    static Vehiculos getInstancia() {
        if (instancia == null) {
            instancia = new Vehiculos();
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
     * Recupera todos los vehículos almacenados en la base de datos.
     *
     * @return lista de vehículos recuperados.
     */
    @Override
    public List<Vehiculo> get() {
        List<Vehiculo> vehiculos = new ArrayList<>();

        String consulta = "SELECT marca, modelo, matricula FROM vehiculos";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultado = sentencia.executeQuery()) {

            while (resultado.next()) {
                String marca = resultado.getString("marca");
                String modelo = resultado.getString("modelo");
                String matricula = resultado.getString("matricula");

                Vehiculo vehiculo = new Vehiculo(marca, modelo, matricula);
                vehiculos.add(vehiculo);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error al obtener los vehículos de MySQL. --> "
                            + e.getMessage(), e);
        }

        return vehiculos;
    }

    /**
     * Inserta un nuevo vehículo en la base de datos.
     *
     * @param vehiculo vehículo que se quiere insertar.
     * @throws TallerMecanicoExcepcion si el vehículo ya existe o no puede insertarse.
     */
    @Override
    public void insertar(Vehiculo vehiculo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(
                vehiculo,
                "No se puede insertar un vehículo nulo.");

        if (buscar(vehiculo) != null) {
            throw new TallerMecanicoExcepcion(
                    "Ya existe un vehículo con esa matrícula.");
        }

        String consulta =
                "INSERT INTO vehiculos (marca, modelo, matricula) VALUES (?, ?, ?)";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, vehiculo.marca());
            sentencia.setString(2, vehiculo.modelo());
            sentencia.setString(3, vehiculo.matricula());

            int filasInsertadas = sentencia.executeUpdate();

            if (filasInsertadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido insertar el vehículo.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al insertar el vehículo en MySQL. --> "
                            + e.getMessage());
        }
    }

    /**
     * Busca un vehículo utilizando su matrícula.
     *
     * @param vehiculo vehículo cuya matrícula se quiere consultar.
     * @return vehículo encontrado o null si no existe.
     */
    @Override
    public Vehiculo buscar(Vehiculo vehiculo) {
        Objects.requireNonNull(
                vehiculo,
                "No se puede buscar un vehículo nulo.");

        String consulta =
                "SELECT marca, modelo, matricula FROM vehiculos WHERE matricula = ?";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, vehiculo.matricula());

            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    String marca = resultado.getString("marca");
                    String modelo = resultado.getString("modelo");
                    String matricula = resultado.getString("matricula");

                    return new Vehiculo(marca, modelo, matricula);
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error al buscar el vehículo en MySQL. --> "
                            + e.getMessage(), e);
        }

        return null;
    }

    /**
     * Elimina un vehículo de la base de datos utilizando su matrícula.
     *
     * La base de datos impedirá el borrado si el vehículo tiene trabajos asociados.
     *
     * @param vehiculo vehículo que se quiere eliminar.
     * @throws TallerMecanicoExcepcion si no existe o no puede eliminarse.
     */
    @Override
    public void borrar(Vehiculo vehiculo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(
                vehiculo,
                "No se puede borrar un vehículo nulo.");

        if (buscar(vehiculo) == null) {
            throw new TallerMecanicoExcepcion(
                    "No existe ningún vehículo con esa matrícula.");
        }

        String consulta = "DELETE FROM vehiculos WHERE matricula = ?";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, vehiculo.matricula());

            int filasEliminadas = sentencia.executeUpdate();

            if (filasEliminadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido eliminar el vehículo.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "No se puede borrar el vehículo porque tiene trabajos asociados "
                            + "o se ha producido un error en MySQL. --> "
                            + e.getMessage());
        }
    }
}