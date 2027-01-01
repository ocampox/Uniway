package com.universidad.uniway.ui.forum

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import androidx.recyclerview.widget.RecyclerView
import com.universidad.uniway.R
import com.universidad.uniway.data.Post
import com.universidad.uniway.data.PostType
import com.universidad.uniway.data.UserRole
import java.text.SimpleDateFormat
import java.util.*

class PostAdapter(
    private val posts: MutableList<Post>,
    private val currentUserRole: UserRole,
    private val getCurrentUserId: () -> String?, // Función para obtener el ID del usuario actual
    private val onPostClick: (Post) -> Unit,
    private val onLikeClick: (Post) -> Unit,
    private val onDislikeClick: (Post) -> Unit,
    private val onCommentClick: (Post) -> Unit,
    private val onEditClick: (Post) -> Unit,
    private val onDeleteClick: (Post) -> Unit,
    private val onAuthorClick: (authorId: String, authorName: String) -> Unit
) : RecyclerView.Adapter<PostAdapter.PostViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imageViewAvatar: ImageView = itemView.findViewById(R.id.imageViewAvatar)
        val textViewAuthor: TextView = itemView.findViewById(R.id.textViewAuthor)
        val textViewProgram: TextView = itemView.findViewById(R.id.textViewProgram)
        val textViewPostType: TextView = itemView.findViewById(R.id.textViewPostType)
        val textViewContent: TextView = itemView.findViewById(R.id.textViewContent)
        val buttonLike: MaterialButton = itemView.findViewById(R.id.layoutLike)
        val buttonDislike: MaterialButton = itemView.findViewById(R.id.layoutDislike)
        val buttonComment: MaterialButton = itemView.findViewById(R.id.layoutComment)

        val layoutAdminActions: View = itemView.findViewById(R.id.layoutAdminActions)
        
        val imageViewEdit: ImageView = itemView.findViewById(R.id.imageViewEdit)
        val imageViewDelete: ImageView = itemView.findViewById(R.id.imageViewDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_post, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = posts[position]
        
        // Cargar foto de perfil del autor usando ProfileImageHelper
        com.universidad.uniway.util.ProfileImageHelper.loadUserProfileImage(
            context = holder.itemView.context,
            imageView = holder.imageViewAvatar,
            userId = post.authorId,
            defaultResId = R.drawable.ic_launcher_foreground
        )
        
        // Configurar información básica
        holder.textViewAuthor.text = post.authorName
        holder.textViewProgram.text = if (post.authorProgram.isNotEmpty()) {
            post.authorProgram
        } else {
            "Programa no especificado"
        }
        holder.textViewContent.text = post.content
        holder.buttonLike.text = post.likeCount.toString()
        holder.buttonDislike.text = post.dislikeCount.toString()
        holder.buttonComment.text = post.commentCount.toString()

        // Configurar tipo de post
        when (post.postType) {
            PostType.NEWS -> {
                holder.textViewPostType.text = "NOTICIA"
                holder.textViewPostType.visibility = View.VISIBLE
                holder.textViewPostType.setBackgroundResource(R.drawable.post_type_background)
            }
            PostType.ALERT -> {
                holder.textViewPostType.text = "ALERTA"
                holder.textViewPostType.visibility = View.VISIBLE
                holder.textViewPostType.setBackgroundResource(R.drawable.post_type_background)
            }
            PostType.ANNOUNCEMENT -> {
                holder.textViewPostType.text = "ANUNCIO"
                holder.textViewPostType.visibility = View.VISIBLE
                holder.textViewPostType.setBackgroundResource(R.drawable.post_type_background)
            }
            else -> {
                holder.textViewPostType.visibility = View.GONE
            }
        }

        // Configurar acciones según el rol del usuario y permisos
        val canEdit = canUserEditPost(post, currentUserRole, getCurrentUserId())
        val canDelete = canUserDeletePost(post, currentUserRole, getCurrentUserId())
        
        // Mostrar botones de edición/eliminación solo si tiene permisos
        if (canEdit || canDelete) {
            holder.layoutAdminActions.visibility = View.VISIBLE
            holder.imageViewEdit.visibility = if (canEdit) View.VISIBLE else View.GONE
            holder.imageViewDelete.visibility = if (canDelete) View.VISIBLE else View.GONE
        } else {
            holder.layoutAdminActions.visibility = View.GONE
        }
        
        // Configurar likes/dislikes - Todos los usuarios pueden dar likes
        holder.buttonLike.visibility = View.VISIBLE
        holder.buttonDislike.visibility = View.VISIBLE
        holder.buttonLike.isEnabled = true
        holder.buttonDislike.isEnabled = true

        // Configurar click listeners
        holder.buttonLike.setOnClickListener { onLikeClick(post) }
        holder.buttonDislike.setOnClickListener { onDislikeClick(post) }
        holder.buttonComment.setOnClickListener { onCommentClick(post) }

        holder.imageViewEdit.setOnClickListener { onEditClick(post) }
        holder.imageViewDelete.setOnClickListener { onDeleteClick(post) }
        
        // Click en el avatar o nombre del autor
        val authorClickListener = View.OnClickListener {
            // No permitir click en el propio perfil
            if (post.authorId != getCurrentUserId()) {
                onAuthorClick(post.authorId, post.authorName)
            }
        }
        holder.imageViewAvatar.setOnClickListener(authorClickListener)
        holder.textViewAuthor.setOnClickListener(authorClickListener)
        
        // Click en el post completo
        holder.itemView.setOnClickListener { onPostClick(post) }
    }

    override fun getItemCount(): Int = posts.size

    fun updatePosts(newPosts: List<Post>) {
        posts.clear()
        posts.addAll(newPosts)
        notifyDataSetChanged()
    }

    fun addPost(post: Post) {
        posts.add(0, post) // Agregar al inicio
        notifyItemInserted(0)
    }

    fun updatePost(post: Post) {
        val index = posts.indexOfFirst { it.id == post.id }
        if (index != -1) {
            posts[index] = post
            notifyItemChanged(index)
        }
    }

    fun removePost(postId: String) {
        val index = posts.indexOfFirst { it.id == postId }
        if (index != -1) {
            posts.removeAt(index)
            notifyItemRemoved(index)
        }
    }

    private fun formatTimestamp(timestamp: Date): String {
        val now = Date()
        val diff = now.time - timestamp.time
        
        return when {
            diff < 60000 -> "Hace un momento"
            diff < 3600000 -> "Hace ${diff / 60000} minutos"
            diff < 86400000 -> "Hace ${diff / 3600000} horas"
            else -> dateFormat.format(timestamp)
        }
    }
    
    /**
     * Verifica si el usuario actual puede editar un post específico
     */
    private fun canUserEditPost(post: Post, userRole: UserRole, userId: String?): Boolean {
        android.util.Log.d("PostAdapter", "=== DEBUG: Verificando permisos de edición ===")
        android.util.Log.d("PostAdapter", "Post ID: ${post.id}")
        android.util.Log.d("PostAdapter", "Post Author ID: ${post.authorId}")
        android.util.Log.d("PostAdapter", "Current User ID: $userId")
        android.util.Log.d("PostAdapter", "User Role: $userRole")
        
        if (userId == null) {
            android.util.Log.d("PostAdapter", "❌ Usuario ID es null")
            return false
        }
        
        // El autor puede editar su propio post
        if (post.authorId == userId) {
            android.util.Log.d("PostAdapter", "✅ Usuario es el autor del post")
            return true
        }
        
        // Administradores pueden editar cualquier post
        if (userRole == UserRole.ADMINISTRATION) {
            android.util.Log.d("PostAdapter", "✅ Usuario es administrador")
            return true
        }
        
        android.util.Log.d("PostAdapter", "❌ Usuario no tiene permisos de edición")
        return false
    }
    
    /**
     * Verifica si el usuario actual puede eliminar un post específico
     */
    private fun canUserDeletePost(post: Post, userRole: UserRole, userId: String?): Boolean {
        android.util.Log.d("PostAdapter", "=== DEBUG: Verificando permisos de eliminación ===")
        android.util.Log.d("PostAdapter", "Post ID: ${post.id}")
        android.util.Log.d("PostAdapter", "Post Author ID: ${post.authorId}")
        android.util.Log.d("PostAdapter", "Current User ID: $userId")
        android.util.Log.d("PostAdapter", "User Role: $userRole")
        
        if (userId == null) {
            android.util.Log.d("PostAdapter", "❌ Usuario ID es null")
            return false
        }
        
        // El autor puede eliminar su propio post
        if (post.authorId == userId) {
            android.util.Log.d("PostAdapter", "✅ Usuario es el autor del post")
            return true
        }
        
        // Administradores pueden eliminar cualquier post
        if (userRole == UserRole.ADMINISTRATION) {
            android.util.Log.d("PostAdapter", "✅ Usuario es administrador")
            return true
        }
        
        android.util.Log.d("PostAdapter", "❌ Usuario no tiene permisos de eliminación")
        return false
    }
}














