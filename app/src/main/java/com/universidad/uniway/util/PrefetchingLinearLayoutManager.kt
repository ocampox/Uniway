package com.universidad.uniway.util

import android.content.Context
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Custom LinearLayoutManager with prefetching optimization.
 * Task 32.3: Implementa prefetching para mejorar el rendimiento del scroll.
 * Requirement 10.2, 15.5
 */
class PrefetchingLinearLayoutManager(
    context: Context,
    orientation: Int = RecyclerView.VERTICAL,
    reverseLayout: Boolean = false
) : LinearLayoutManager(context, orientation, reverseLayout) {

    init {
        // Task 32.3: Habilitar prefetching con múltiples items
        // Esto pre-carga las vistas mientras el usuario está scrolleando
        isItemPrefetchEnabled = true
        
        // Configurar cuántos items pre-cargar durante el scroll idle
        // Mayor número = más memoria pero scroll más suave
        initialPrefetchItemCount = 4
    }

    /**
     * Override para personalizar el número de items a prefetch durante scroll
     */
    override fun getExtraLayoutSpace(state: RecyclerView.State): Int {
        // Agregar espacio extra para renderizar items fuera de pantalla
        // Esto reduce el lag cuando el usuario scrollea rápido
        return 300 // 300dp de espacio extra
    }

    /**
     * Callback para colectar información de prefetching cuando el RecyclerView está idle
     */
    override fun collectAdjacentPrefetchPositions(
        dx: Int,
        dy: Int,
        state: RecyclerView.State,
        layoutPrefetchRegistry: LayoutPrefetchRegistry
    ) {
        super.collectAdjacentPrefetchPositions(dx, dy, state, layoutPrefetchRegistry)
        
        // El super ya maneja el prefetching básico
        // Aquí podríamos agregar lógica personalizada si es necesario
    }
}
