package com.universidad.uniway.util

import android.content.Context
import android.net.Uri
import android.widget.ImageView
import com.universidad.uniway.R

/**
 * Helper para cargar fotos de perfil en ImageViews.
 * 
 * Este helper permite mostrar las fotos de perfil de usuarios en cualquier
 * parte de la app (foro, chat, solicitudes, etc.).
 */
object ProfileImageHelper {
    
    /**
     * Carga la foto de perfil del usuario actual en un ImageView.
     * 
     * @param context Contexto de la aplicación
     * @param imageView ImageView donde se mostrará la foto
     * @param defaultResId ID del recurso drawable por defecto (opcional)
     */
    fun loadCurrentUserProfileImage(
        context: Context,
        imageView: ImageView,
        defaultResId: Int = R.drawable.ic_launcher_foreground
    ) {
        val tokenManager = com.universidad.uniway.network.TokenManager(context)
        val userId = tokenManager.getUserId()
        
        if (userId != null) {
            loadUserProfileImage(context, imageView, userId, defaultResId)
        } else {
            imageView.setImageResource(defaultResId)
        }
    }
    
    /**
     * Carga la foto de perfil de un usuario específico en un ImageView.
     * 
     * @param context Contexto de la aplicación
     * @param imageView ImageView donde se mostrará la foto
     * @param userId ID del usuario
     * @param defaultResId ID del recurso drawable por defecto (opcional)
     */
    fun loadUserProfileImage(
        context: Context,
        imageView: ImageView,
        userId: String,
        defaultResId: Int = R.drawable.ic_launcher_foreground
    ) {
        try {
            val prefs = context.getSharedPreferences("uniway_prefs", Context.MODE_PRIVATE)
            val uriString = prefs.getString("profile_image_uri_$userId", null)
            
            if (uriString != null) {
                val uri = Uri.parse(uriString)
                imageView.setImageURI(uri)
            } else {
                imageView.setImageResource(defaultResId)
            }
        } catch (e: Exception) {
            android.util.Log.e("ProfileImageHelper", "Error loading profile image for user $userId", e)
            imageView.setImageResource(defaultResId)
        }
    }
    
    /**
     * Obtiene la URI de la foto de perfil del usuario actual.
     * 
     * @param context Contexto de la aplicación
     * @return URI de la foto o null si no existe
     */
    fun getCurrentUserProfileImageUri(context: Context): Uri? {
        val tokenManager = com.universidad.uniway.network.TokenManager(context)
        val userId = tokenManager.getUserId() ?: return null
        return getUserProfileImageUri(context, userId)
    }
    
    /**
     * Obtiene la URI de la foto de perfil de un usuario específico.
     * 
     * @param context Contexto de la aplicación
     * @param userId ID del usuario
     * @return URI de la foto o null si no existe
     */
    fun getUserProfileImageUri(context: Context, userId: String): Uri? {
        return try {
            val prefs = context.getSharedPreferences("uniway_prefs", Context.MODE_PRIVATE)
            val uriString = prefs.getString("profile_image_uri_$userId", null)
            if (uriString != null) Uri.parse(uriString) else null
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * Verifica si un usuario tiene foto de perfil guardada.
     * 
     * @param context Contexto de la aplicación
     * @param userId ID del usuario
     * @return true si tiene foto, false si no
     */
    fun hasProfileImage(context: Context, userId: String): Boolean {
        return getUserProfileImageUri(context, userId) != null
    }
}
