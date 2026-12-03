package com.novafilemanager.viewmodel

import com.novafilemanager.repository.FileRepository

object FileViewModelFactory {
    fun create(repository: FileRepository): FileViewModel = FileViewModel(repository)
}
