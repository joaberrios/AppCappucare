
package com.example.appcappucare.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcappucare.data.local.CappucareDatabase
import com.example.appcappucare.model.Producto
import com.example.appcappucare.repository.ProductoRepository
import com.example.appcappucare.utils.NotificacionUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProductoViewModel(
    application: Application,
    private val repository: ProductoRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        ProductoRepository(
            CappucareDatabase.obtenerBaseDatos(application).productoDao()
        )
    )

    val productos = repository.productos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun sincronizarProductosDesdeServidor() {
        viewModelScope.launch {
            try {
                repository.sincronizarProductos()
                Log.d("CAPPUCARE_SYNC", "Sincronización de productos finalizada")
            } catch (e: Exception) {
                Log.e("CAPPUCARE_SYNC", "Error al sincronizar productos", e)
            }
        }
    }

    fun agregarProducto(
        nombre: String,
        categoria: String,
        precio: String,
        stock: String,
        stockMinimo: String,
        onResultado: (String, Boolean) -> Unit,
        fotoUri: String? = null
    ) {
        if (nombre.isBlank()) {
            onResultado("El nombre es obligatorio", false)
            return
        }

        if (categoria.isBlank()) {
            onResultado("La categoría es obligatoria", false)
            return
        }

        val precioNumero = precio.toDoubleOrNull()
        val stockNumero = stock.toIntOrNull()
        val minimoNumero = stockMinimo.toIntOrNull()

        if (precioNumero == null || !precioNumero.isFinite() || precioNumero <= 0) {
            onResultado("Ingresa un precio válido mayor a cero", false)
            return
        }

        if (stockNumero == null || stockNumero < 0) {
            onResultado("Ingresa un stock válido", false)
            return
        }

        if (minimoNumero == null || minimoNumero < 0) {
            onResultado("Ingresa un stock mínimo válido", false)
            return
        }

        val producto = Producto(
            id = 0,
            nombre = nombre.trim(),
            categoria = categoria.trim(),
            precio = precioNumero,
            stock = stockNumero,
            stockMinimo = minimoNumero,
            fotoUri = fotoUri
        )

        viewModelScope.launch {
            try {
                repository.agregarProducto(producto)
                onResultado("Producto agregado correctamente", true)
            } catch (e: Exception) {
                Log.e("CAPPUCARE_SYNC", "Error al guardar producto", e)
                onResultado("Error al guardar el producto", false)
            }
        }
    }

    fun registrarMovimiento(
        id: Int,
        cantidad: Int,
        entrada: Boolean,
        onResultado: (String, Boolean) -> Unit
    ) {
        if (cantidad <= 0) {
            onResultado("La cantidad debe ser mayor a cero", false)
            return
        }

        viewModelScope.launch {
            try {
                val resultado = repository.registrarMovimiento(
                    id,
                    cantidad,
                    entrada
                )

                if (!resultado) {
                    onResultado(
                        "No se pudo registrar el movimiento. Revisa el stock disponible.",
                        false
                    )
                    return@launch
                }

                if (!entrada) {
                    try {
                        val producto = repository.obtenerProductoPorId(id)

                        if (producto != null &&
                            producto.stock <= producto.stockMinimo
                        ) {
                            NotificacionUtils.mostrarNotificacionStockBajo(
                                getApplication(),
                                producto.nombre,
                                producto.stock
                            )
                        }
                    } catch (e: Exception) {
                        Log.e(
                            "CAPPUCARE_NOTIFICACION",
                            "No se pudo mostrar la notificación",
                            e
                        )
                    }
                }

                onResultado("Movimiento registrado correctamente", true)

            } catch (e: Exception) {
                Log.e("CAPPUCARE_MOVIMIENTO", "Error al registrar movimiento", e)
                onResultado("Error al registrar el movimiento", false)
            }
        }
    }

    fun obtenerProductosStockBajo(): List<Producto> {
        return productos.value.filter {
            it.stock <= it.stockMinimo
        }
    }

    fun obtenerTotalProductos(): Int {
        return productos.value.size
    }

    fun obtenerTotalUnidades(): Int {
        return productos.value.sumOf {
            it.stock
        }
    }

    fun editarProducto(
        producto: Producto,
        nombre: String,
        categoria: String,
        precio: String,
        stockMinimo: String,
        onResultado: (String, Boolean) -> Unit
    ) {
        if (nombre.isBlank()) {
            onResultado("El nombre es obligatorio", false)
            return
        }

        if (categoria.isBlank()) {
            onResultado("La categoría es obligatoria", false)
            return
        }

        val precioNumero = precio.toDoubleOrNull()
        val minimoNumero = stockMinimo.toIntOrNull()

        if (precioNumero == null || !precioNumero.isFinite() || precioNumero <= 0) {
            onResultado("Ingresa un precio válido mayor a cero", false)
            return
        }

        if (minimoNumero == null || minimoNumero < 0) {
            onResultado("Ingresa un stock mínimo válido", false)
            return
        }

        val productoActualizado = producto.copy(
            nombre = nombre.trim(),
            categoria = categoria.trim(),
            precio = precioNumero,
            stockMinimo = minimoNumero
        )

        viewModelScope.launch {
            try {
                repository.actualizarProducto(productoActualizado)
                onResultado("Producto actualizado correctamente", true)
            } catch (e: Exception) {
                Log.e("CAPPUCARE_PRODUCTO", "Error al actualizar producto", e)
                onResultado("Error al actualizar el producto", false)
            }
        }
    }

    fun eliminarProducto(
        id: Int,
        onResultado: (String, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.eliminarProducto(id)
                onResultado("Producto eliminado correctamente", true)
            } catch (e: Exception) {
                Log.e("CAPPUCARE_PRODUCTO", "Error al eliminar producto", e)
                onResultado("Error al eliminar el producto", false)
            }
        }
    }

    fun sincronizarProductoConServidor(
        id: Int,
        onResultado: ((String, Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                repository.sincronizarProductoConServidor(id)
                onResultado?.invoke("Producto sincronizado correctamente", true)
            } catch (e: Exception) {
                Log.e("CAPPUCARE_SYNC", "Error al sincronizar producto", e)
                onResultado?.invoke("Error al sincronizar el producto", false)
            }
        }
    }
}
