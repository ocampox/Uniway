package com.universidad.uniway

import android.app.Application
import android.util.Log
import io.reactivex.exceptions.UndeliverableException
import io.reactivex.plugins.RxJavaPlugins
import java.io.IOException
import java.net.SocketException

/**
 * Application class principal para UniWay.
 * 
 * Configuraciones globales:
 * - RxJava error handler (Bug #10)
 * - Inicialización de librerías
 * 
 * Bug #10 - Corregido: RxJava error handler global implementado
 */
class UniWayApplication : Application() {

    companion object {
        private const val TAG = "UniWayApplication"
        
        // Cambiar a false en producción
        private const val DEBUG_MODE = true
    }

    override fun onCreate() {
        super.onCreate()
        
        // Bug #10: Configurar RxJava error handler global
        setupRxJavaErrorHandler()
        
        Log.d(TAG, "UniWay Application started")
    }

    /**
     * Configura un error handler global para RxJava.
     * 
     * Maneja errores no capturados en observables que previenen crashes de la app.
     * 
     * Tipos de errores manejados:
     * - IOException: Errores de red
     * - SocketException: Problemas de conexión
     * - InterruptedException: Hilos cancelados
     * - NullPointerException: Referencias nulas
     * - IllegalArgumentException: Argumentos inválidos
     * - IllegalStateException: Estado inválido
     * - UndeliverableException: Errores que no pueden ser entregados
     * 
     * Bug #10 - Corregido
     */
    private fun setupRxJavaErrorHandler() {
        RxJavaPlugins.setErrorHandler { throwable ->
            var error: Throwable = throwable
            
            // Desenvolver UndeliverableException
            if (error is UndeliverableException) {
                error = error.cause ?: error
            }
            
            when (error) {
                // Errores de red - normal durante pérdida de conexión
                is IOException, is SocketException -> {
                    Log.w(TAG, "RxJava: Network error - ${error.message}")
                    // No hacer nada, es esperado
                    return@setErrorHandler
                }
                
                // Hilo cancelado/interrumpido - normal durante dispose
                is InterruptedException -> {
                    Log.d(TAG, "RxJava: Thread interrupted")
                    // No hacer nada, es esperado
                    return@setErrorHandler
                }
                
                // Errores de programación - deben ser corregidos
                is NullPointerException, is IllegalArgumentException -> {
                    Log.e(TAG, "RxJava: Programming error", error)
                    // En desarrollo, lanzar la excepción para debug
                    // En producción, solo logear
                    if (DEBUG_MODE) {
                        Thread.currentThread().uncaughtExceptionHandler
                            ?.uncaughtException(Thread.currentThread(), error)
                    }
                    return@setErrorHandler
                }
                
                // Errores de estado - pueden indicar bugs
                is IllegalStateException -> {
                    Log.e(TAG, "RxJava: Illegal state", error)
                    if (DEBUG_MODE) {
                        Thread.currentThread().uncaughtExceptionHandler
                            ?.uncaughtException(Thread.currentThread(), error)
                    }
                    return@setErrorHandler
                }
                
                // Otros errores desconocidos
                else -> {
                    Log.e(TAG, "RxJava: Unhandled error", error)
                    // En desarrollo, lanzar para debug
                    // En producción, solo logear para evitar crashes
                    if (DEBUG_MODE) {
                        Thread.currentThread().uncaughtExceptionHandler
                            ?.uncaughtException(Thread.currentThread(), error)
                    }
                }
            }
        }
        
        Log.d(TAG, "RxJava error handler configured")
    }
}
