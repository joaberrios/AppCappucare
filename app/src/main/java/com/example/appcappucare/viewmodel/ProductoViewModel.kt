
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
                val importados = repository.importarProductosDesdeServidor()

                Log.d(
                    "CAPPUCARE_SYNC",
                    "Productos importados desde PostgreSQL: $importados"
                )
            } catch (e: Exception) {
                Log.e(
                    "CAPPUCARE_SYNC",
                    "Error al importar productos desde PostgreSQL",
                    e
                )
            }
        }
    }

    fun agregarProducto(
        producto: Producto,
        onResultado: (String, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (producto.nombre.isBlank()) {
                    onResultado("El nombre es obligatorio", false)
                    return@launch
                }

                if (producto.categoria.isBlank()) {
                    onResultado("La categoría es obligatoria", false)
                    return@launch
                }

                if (producto.precio < 0 ||
                    producto.stock < 0 ||
                    producto.stockMinimo < 0
                ) {
                    onResultado("Los valores no pueden ser negativos", false)
                    return@launch
                }

                repository.agregarProducto(producto)
                onResultado("Producto agregado correctamente", true)

            } catch (e: Exception) {
                onResultado(
                    "Error al agregar producto: ${e.message}",
                    false
                )
            }
        }
    }

    fun registrarMovimiento(
        id: Int,
        cantidad: Int,
        entrada: Boolean,
        onResultado: (String, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (cantidad <= 0) {
                    onResultado("La cantidad debe ser mayor a cero", false)
                    return@launch
                }

                val resultado = repository.registrarMovimiento(
                    id,
                    cantidad,
                    entrada
                )

                if (resultado) {
                    if (!entrada) {
                        val productoActualizado =
                            repository.obtenerProductoPorId(id)

                        if (productoActualizado != null &&
                            productoActualizado.stockBajo
                        ) {
                            NotificacionUtils.mostrarStockBajo(
                                getApplication(),
                                productoActualizado.id,
                                productoActualizado.nombre,
                                productoActualizado.stock
                            )
                        }
                    }

                    onResultado("Movimiento registrado correctamente", true)
                } else {
                    onResultado(
                        "No se pudo registrar el movimiento. Revisa el stock y la cantidad.",
                        false
                    )
                }

            } catch (e: Exception) {
                onResultado(
                    "Error al registrar movimiento: ${e.message}",
                    false
                )
            }
        }
    }

    suspend fun obtenerProductosStockBajo(): List<Producto> {
        return productos.value.filter { it.stockBajo }
    }

    suspend fun obtenerTotalProductos(): Int {
        return productos.value.size
    }

    suspend fun obtenerTotalUnidades(): Int {
        return productos.value.sumOf { it.stock }
    }

    fun editarProducto(
        producto: Producto,
        onResultado: (String, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (producto.nombre.isBlank()) {
                    onResultado("El nombre es obligatorio", false)
                    return@launch
                }

                if (producto.categoria.isBlank()) {
                    onResultado("La categoría es obligatoria", false)
                    return@launch
                }

                if (producto.precio < 0 ||
                    producto.stockMinimo < 0 ||
                    producto.stock < 0
                ) {
                    onResultado("Los valores no pueden ser negativos", false)
                    return@launch
                }

                repository.actualizarProducto(producto.copy())
                onResultado("Producto actualizado correctamente", true)

            } catch (e: Exception) {
                onResultado(
                    "Error al actualizar producto: ${e.message}",
                    false
                )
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
                onResultado(
                    "Error al eliminar producto: ${e.message}",
                    false
                )
            }
        }
    }

    fun sincronizarProductoConServidor(
        idLocal: Int,
        onResultado: (String, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val mensaje =
                    repository.sincronizarProductoPendiente(idLocal)

                val correcto = mensaje.startsWith("Producto sincronizado:")

                onResultado(mensaje, correcto)

            } catch (e: Exception) {
                onResultado(
                    "Error al sincronizar: ${e.message}",
                    false
                )
            }
        }
    }
}
