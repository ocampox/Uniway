package com.universidad.uniway.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.universidad.uniway.data.local.dao.ChatDao
import com.universidad.uniway.data.local.entity.ChatMessageEntity
import com.universidad.uniway.data.local.entity.ConversationEntity

/**
 * Base de datos Room para la aplicación UniWay.
 * Incluye entidades para chat y conversaciones.
 * 
 * Requirements: 10.6
 */
@Database(
    entities = [
        ChatMessageEntity::class,
        ConversationEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    
    /**
     * DAO para operaciones de chat.
     */
    abstract fun chatDao(): ChatDao
    
    companion object {
        private const val DATABASE_NAME = "uniway_database"
        
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        /**
         * Obtiene la instancia singleton de la base de datos.
         */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration() // Para desarrollo
                    .build()
                
                INSTANCE = instance
                instance
            }
        }
        
        /**
         * Limpia la instancia de la base de datos (útil para testing).
         */
        fun clearInstance() {
            INSTANCE = null
        }
    }
}
