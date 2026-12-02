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
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Cliente;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.IClientes;

/**
 * Gestiona la persistencia de los clientes mediante una conexión JDBC con MySQL.
 */
public class Clientes implements IClientes {

    private static Clientes instancia;

    private Connection conexion;

    // Datos de conexión con la base de datos.
    private static final String URL =
            "jdbc:mysql://taller-mecanico.cbom8s2kmcbt.us-east-1.rds.amazonaws.com:3306/tallerMecanico?sslMode=REQUIRED";

    private static final String USUARIO = "admin";
    private static final String CONTRASENA = "INTRODUCIR_CONTRASEÑA_ACTUAL";

    /**
     * Constructor privado para aplicar el patrón Singleton.
     */
    private Clientes() {
    }

    /**
     * Devuelve la única instancia de la clase.
     *
     * @return instancia de Clientes.
     */
    static Clientes getInstancia() {
        if (instancia == null) {
            instancia = new Clientes();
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
     * Recupera todos los clientes almacenados en la base de datos.
     *
     * @return lista de clientes recuperados.
     */
    @Override
    public List<Cliente> get() {
        List<Cliente> clientes = new ArrayList<>();

        String consulta = "SELECT nombre, dni, telefono FROM clientes";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultado = sentencia.executeQuery()) {

            while (resultado.next()) {
                String nombre = resultado.getString("nombre");
                String dni = resultado.getString("dni");
                String telefono = resultado.getString("telefono");

                Cliente cliente = new Cliente(nombre, dni, telefono);
                clientes.add(cliente);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error al obtener los clientes de MySQL. --> "
                            + e.getMessage(), e);
        }

        return clientes;
    }

    /**
     * Inserta un nuevo cliente en la base de datos.
     *
     * @param cliente cliente que se quiere insertar.
     * @throws TallerMecanicoExcepcion si el cliente ya existe o no puede insertarse.
     */
    @Override
    public void insertar(Cliente cliente) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(
                cliente,
                "No se puede insertar un cliente nulo.");

        if (buscar(cliente) != null) {
            throw new TallerMecanicoExcepcion(
                    "Ya existe un cliente con ese DNI.");
        }

        String consulta =
                "INSERT INTO clientes (nombre, dni, telefono) VALUES (?, ?, ?)";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, cliente.getNombre());
            sentencia.setString(2, cliente.getDni());
            sentencia.setString(3, cliente.getTelefono());

            int filasInsertadas = sentencia.executeUpdate();

            if (filasInsertadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido insertar el cliente.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al insertar el cliente en MySQL. --> "
                            + e.getMessage());
        }
    }

    /**
     * Busca un cliente utilizando su DNI.
     *
     * @param cliente cliente cuyo DNI se quiere consultar.
     * @return cliente encontrado o null si no existe.
     */
    @Override
    public Cliente buscar(Cliente cliente) {
        Objects.requireNonNull(
                cliente,
                "No se puede buscar un cliente nulo.");

        String consulta =
                "SELECT nombre, dni, telefono FROM clientes WHERE dni = ?";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, cliente.getDni());

            try (ResultSet resultado = sentencia.executeQuery()) {
                if (resultado.next()) {
                    String nombre = resultado.getString("nombre");
                    String dni = resultado.getString("dni");
                    String telefono = resultado.getString("telefono");

                    return new Cliente(nombre, dni, telefono);
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Error al buscar el cliente en MySQL. --> "
                            + e.getMessage(), e);
        }

        return null;
    }

    /**
     * Modifica el nombre y el teléfono de un cliente identificado por su DNI.
     *
     * Los datos que se reciban como null o en blanco se mantienen sin cambios.
     *
     * @param cliente cliente que se quiere modificar.
     * @param nombre nuevo nombre.
     * @param telefono nuevo teléfono.
     * @return cliente con los datos actualizados.
     * @throws TallerMecanicoExcepcion si el cliente no existe o no puede modificarse.
     */
    @Override
    public Cliente modificar(Cliente cliente, String nombre, String telefono)
            throws TallerMecanicoExcepcion {

        Objects.requireNonNull(
                cliente,
                "No se puede modificar un cliente nulo.");

        Cliente clienteEncontrado = buscar(cliente);

        if (clienteEncontrado == null) {
            throw new TallerMecanicoExcepcion(
                    "No existe ningún cliente con ese DNI.");
        }

        // Calculamos los nuevos datos sin modificar todavía el objeto original.
        String nuevoNombre = clienteEncontrado.getNombre();
        String nuevoTelefono = clienteEncontrado.getTelefono();

        if (nombre != null && !nombre.isBlank()) {
            nuevoNombre = nombre;
        }

        if (telefono != null && !telefono.isBlank()) {
            nuevoTelefono = telefono;
        }

        String consulta =
                "UPDATE clientes SET nombre = ?, telefono = ? WHERE dni = ?";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, nuevoNombre);
            sentencia.setString(2, nuevoTelefono);
            sentencia.setString(3, clienteEncontrado.getDni());

            int filasActualizadas = sentencia.executeUpdate();

            if (filasActualizadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido modificar el cliente.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "Error al modificar el cliente en MySQL. --> "
                            + e.getMessage());
        }

        // Actualizamos el objeto solamente después de guardar los cambios.
        clienteEncontrado.setNombre(nuevoNombre);
        clienteEncontrado.setTelefono(nuevoTelefono);

        return clienteEncontrado;
    }

    /**
     * Elimina un cliente de la base de datos utilizando su DNI.
     *
     * La base de datos impedirá el borrado si el cliente tiene trabajos asociados.
     *
     * @param cliente cliente que se quiere eliminar.
     * @throws TallerMecanicoExcepcion si no existe o no puede eliminarse.
     */
    @Override
    public void borrar(Cliente cliente) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(
                cliente,
                "No se puede borrar un cliente nulo.");

        if (buscar(cliente) == null) {
            throw new TallerMecanicoExcepcion(
                    "No existe ningún cliente con ese DNI.");
        }

        String consulta = "DELETE FROM clientes WHERE dni = ?";

        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, cliente.getDni());

            int filasEliminadas = sentencia.executeUpdate();

            if (filasEliminadas == 0) {
                throw new TallerMecanicoExcepcion(
                        "No se ha podido eliminar el cliente.");
            }

        } catch (SQLException e) {
            throw new TallerMecanicoExcepcion(
                    "No se puede borrar el cliente porque tiene trabajos asociados "
                            + "o se ha producido un error en MySQL. --> "
                            + e.getMessage());
        }
    }
}