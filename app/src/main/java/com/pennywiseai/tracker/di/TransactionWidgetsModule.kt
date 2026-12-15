package com.pennywiseai.tracker.di

import com.pennywiseai.tracker.core.TransactionWidgets
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Ledger has no widgets: transaction changes have nothing to refresh. */
@Module
@InstallIn(SingletonComponent::class)
object TransactionWidgetsModule {
    @Provides
    fun provideTransactionWidgets(): TransactionWidgets = TransactionWidgets {}
}
