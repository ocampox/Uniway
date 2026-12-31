package com.universidad.uniway.util

import android.widget.ImageView
import coil.load
import coil.request.CachePolicy
import coil.transform.CircleCropTransformation
import com.universidad.uniway.R

/**
 * Utility object for loading images with Coil and caching
 */
object ImageLoader {
    
    /**
     * Load a profile picture with caching and circular transformation
     * @param imageView The ImageView to load the image into
     * @param imageUrl The URL of the image to load
     * @param placeholder Optional placeholder drawable resource
     * @param error Optional error drawable resource
     */
    fun loadProfilePicture(
        imageView: ImageView,
        imageUrl: String?,
        placeholder: Int = R.drawable.ic_profile,
        error: Int = R.drawable.ic_profile
    ) {
        imageView.load(imageUrl) {
            crossfade(true)
            crossfade(200) // 200ms fade animation
            placeholder(placeholder)
            error(error)
            transformations(CircleCropTransformation())
            // Memory cache enabled by default
            memoryCachePolicy(CachePolicy.ENABLED)
            // Disk cache enabled by default
            diskCachePolicy(CachePolicy.ENABLED)
            // Network cache for HTTP responses
            networkCachePolicy(CachePolicy.ENABLED)
        }
    }
    
    /**
     * Load a regular image with caching (not circular)
     * @param imageView The ImageView to load the image into
     * @param imageUrl The URL of the image to load
     * @param placeholder Optional placeholder drawable resource
     * @param error Optional error drawable resource
     */
    fun loadImage(
        imageView: ImageView,
        imageUrl: String?,
        placeholder: Int? = null,
        error: Int? = null
    ) {
        imageView.load(imageUrl) {
            crossfade(true)
            crossfade(200)
            placeholder?.let { placeholder(it) }
            error?.let { error(it) }
            memoryCachePolicy(CachePolicy.ENABLED)
            diskCachePolicy(CachePolicy.ENABLED)
            networkCachePolicy(CachePolicy.ENABLED)
        }
    }
    
    /**
     * Preload an image into the cache without displaying it
     * Useful for prefetching images before they are needed
     * @param imageUrl The URL of the image to preload
     */
    fun preloadImage(imageView: ImageView, imageUrl: String?) {
        imageView.load(imageUrl) {
            memoryCachePolicy(CachePolicy.ENABLED)
            diskCachePolicy(CachePolicy.ENABLED)
        }
    }
}
