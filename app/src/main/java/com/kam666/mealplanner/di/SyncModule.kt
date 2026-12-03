package com.kam666.mealplanner.di

import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.kam666.mealplanner.data.repository.FirestoreCloudBackupRepository
import com.kam666.mealplanner.domain.repository.CloudBackupRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SyncModule {

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore = Firebase.firestore

    @Provides
    @Singleton
    fun provideCloudBackupRepository(impl: FirestoreCloudBackupRepository): CloudBackupRepository = impl
}
