
suspend fun agregarProducto(producto: Producto) {
    val idLocal = dao.insertarProducto(
        ProductoEntity(
            nombre = producto.nombre,
            categoria = producto.categoria,
            precio = producto.precio,
            stock = producto.stock,
            stockMinimo = producto.stockMinimo,
            fotoUri = producto.fotoUri
        )
    ).toInt()

    try {
        val resultado = sincronizarProductoPendiente(idLocal)

        android.util.Log.d(
            "CAPPUCARE_SYNC",
            resultado
        )
    } catch (e: Exception) {
        android.util.Log.e(
            "CAPPUCARE_SYNC",
            "Producto guardado localmente. Pendiente de sincronización.",
            e
        )
    }
}
