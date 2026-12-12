
package com.example.appcappucare.viewmodel

import android.app.Application
import com.example.appcappucare.model.Producto
import com.example.appcappucare.repository.ProductoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

@OptIn(ExperimentalCoroutinesApi::class)
class ProductoViewModelTest {

    private val despachador = StandardTestDispatcher()
    private lateinit var repositorio: ProductoRepository
    private lateinit var vm: ProductoViewModel

    @Before
    fun preparar() {
        Dispatchers.setMain(despachador)

        repositorio = mock(ProductoRepository::class.java)

        doReturn(flowOf(emptyList<Producto>()))
            .`when`(repositorio).productos

        val aplicacion = mock(Application::class.java)

        vm = ProductoViewModel(aplicacion, repositorio)
    }

    @After
    fun finalizar() {
        Dispatchers.resetMain()
    }

    private fun comprobarError(producto: Producto) = runTest {
        var mensaje = ""
        var correcto = true

        vm.agregarProducto(producto) { texto, exito ->
            mensaje = texto
            correcto = exito
        }

        despachador.scheduler.advanceUntilIdle()

        assertFalse(correcto)
        assertTrue(mensaje.isNotBlank())
    }

    @Test
    fun rechazaNombreVacio() = comprobarError(
        Producto(0, "", "Medicamentos", 1000.0, 10, 5)
    )

    @Test
    fun rechazaCategoriaVacia() = comprobarError(
        Producto(0, "Paracetamol", "", 1000.0, 10, 5)
    )

    @Test
    fun rechazaPrecioNegativo() = comprobarError(
        Producto(0, "Paracetamol", "Medicamentos", -100.0, 10, 5)
    )

    @Test
    fun rechazaStockNegativo() = comprobarError(
        Producto(0, "Paracetamol", "Medicamentos", 1000.0, -2, 5)
    )

    @Test
    fun rechazaStockMinimoNegativo() = comprobarError(
        Producto(0, "Paracetamol", "Medicamentos", 1000.0, 10, -1)
    )

    @Test
    fun agregarProductoCorrectamente() = runTest {
        var mensaje = ""
        var correcto = false

        val producto = Producto(
            0, "Paracetamol", "Medicamentos", 1500.0, 10, 5
        )

        vm.agregarProducto(producto) { texto, exito ->
            mensaje = texto
            correcto = exito
        }

        advanceUntilIdle()

        assertTrue(correcto)
        assertEquals("Producto agregado correctamente", mensaje)
    }

    @Test
    fun agregarProductoConDatosEspaciados() = runTest {
        var correcto = false

        val producto = Producto(
            0, "  Paracetamol  ", "  Medicamentos  ", 1500.0, 0, 0
        )

        vm.agregarProducto(producto) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertTrue(correcto)
    }

    @Test
    fun movimientoConCantidadCeroEsRechazado() = runTest {
        var correcto = true

        vm.registrarMovimiento(1, 0, false) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
    }

    @Test
    fun movimientoConCantidadNegativaEsRechazado() = runTest {
        var correcto = true

        vm.registrarMovimiento(1, -3, true) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
    }

    @Test
    fun sincronizacionExitosaViewModel() = runTest {
        var mensaje = ""
        var correcto = false

        doReturn("Producto sincronizado: Paracetamol")
            .`when`(repositorio).sincronizarProductoPendiente(1)

        vm.sincronizarProductoConServidor(1) { texto, exito ->
            mensaje = texto
            correcto = exito
        }

        advanceUntilIdle()

        assertTrue(correcto)
        assertEquals("Producto sincronizado: Paracetamol", mensaje)
    }

    @Test
    fun productoYaVinculadoViewModel() = runTest {
        var mensaje = ""
        var correcto = true

        doReturn("Este producto ya esta vinculado al servidor")
            .`when`(repositorio).sincronizarProductoPendiente(1)

        vm.sincronizarProductoConServidor(1) { texto, exito ->
            mensaje = texto
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
        assertEquals(
            "Este producto ya esta vinculado al servidor",
            mensaje
        )
    }

    @Test
    fun eliminarProductoCorrectamenteViewModel() = runTest {
        var mensaje = ""
        var correcto = false

        vm.eliminarProducto(1) { texto, exito ->
            mensaje = texto
            correcto = exito
        }

        advanceUntilIdle()

        assertTrue(correcto)
        assertEquals("Producto eliminado correctamente", mensaje)
    }

    @Test
    fun errorAlEliminarProductoViewModel() = runTest {
        var mensaje = ""
        var correcto = true

        doAnswer {
            throw IllegalStateException("Error simulado")
        }.`when`(repositorio).eliminarProducto(1)

        vm.eliminarProducto(1) { texto, exito ->
            mensaje = texto
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
        assertTrue(mensaje.contains("Error al eliminar producto"))
        assertTrue(mensaje.contains("Error simulado"))
    }

    @Test
    fun entradaStockExitosaViewModel() = runTest {
        var mensaje = ""
        var correcto = false

        doReturn(true)
            .`when`(repositorio).registrarMovimiento(1, 5, true)

        vm.registrarMovimiento(1, 5, true) { texto, exito ->
            mensaje = texto
            correcto = exito
        }

        advanceUntilIdle()

        assertTrue(correcto)
        assertTrue(mensaje.isNotBlank())
    }

    @Test
    fun ventaStockExitosaViewModel() = runTest {
        var correcto = false

        doReturn(true)
            .`when`(repositorio).registrarMovimiento(1, 2, false)

        vm.registrarMovimiento(1, 2, false) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertTrue(correcto)
    }

    @Test
    fun movimientoRechazadoViewModel() = runTest {
        var correcto = true

        doReturn(false)
            .`when`(repositorio).registrarMovimiento(1, 20, false)

        vm.registrarMovimiento(1, 20, false) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
    }

    @Test
    fun calculaTotalProductosViewModel() = runTest {
        assertEquals(0, vm.obtenerTotalProductos())
    }

    @Test
    fun calculaTotalUnidadesViewModel() = runTest {
        assertEquals(0, vm.obtenerTotalUnidades())
    }

    @Test
    fun obtieneProductosStockBajoViewModel() = runTest {
        assertTrue(vm.obtenerProductosStockBajo().isEmpty())
    }

    @Test
    fun editarRechazaNombreVacio() = runTest {
        val producto = Producto(
            1, "", "Medicamentos", 1000.0, 10, 5
        )

        var correcto = true

        vm.editarProducto(producto) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
    }

    @Test
    fun editarRechazaCategoriaVacia() = runTest {
        val producto = Producto(
            1, "Paracetamol", "", 1000.0, 10, 5
        )

        var correcto = true

        vm.editarProducto(producto) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
    }

    @Test
    fun editarRechazaPrecioInvalido() = runTest {
        val producto = Producto(
            1, "Paracetamol", "Medicamentos", -100.0, 10, 5
        )

        var correcto = true

        vm.editarProducto(producto) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
    }

    @Test
    fun editarRechazaStockMinimoInvalido() = runTest {
        val producto = Producto(
            1, "Paracetamol", "Medicamentos", 1000.0, 10, -1
        )

        var correcto = true

        vm.editarProducto(producto) { _, exito ->
            correcto = exito
        }

        advanceUntilIdle()

        assertFalse(correcto)
    }
}
