package com.apnasahara.app.data.repository

import com.apnasahara.app.data.local.dao.EmergencyContactDao
import com.apnasahara.app.data.local.entity.EmergencyContactEntity
import com.apnasahara.app.domain.model.EmergencyContact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class EmergencyContactRepository(
    private val emergencyContactDao: EmergencyContactDao
) {

    fun getAllByPriority(): Flow<List<EmergencyContact>> {
        return emergencyContactDao.getAllByPriority().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getActiveContacts(): Flow<List<EmergencyContact>> {
        return emergencyContactDao.getActiveContacts().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getById(id: Long): EmergencyContact? {
        return emergencyContactDao.getById(id)?.toDomain()
    }

    suspend fun insertContact(contact: EmergencyContact): Long {
        return emergencyContactDao.insert(contact.toEntity())
    }

    suspend fun updateContact(contact: EmergencyContact) {
        emergencyContactDao.update(contact.toEntity())
    }

    suspend fun deleteContact(contact: EmergencyContact) {
        emergencyContactDao.delete(contact.toEntity())
    }

    companion object {
        fun EmergencyContactEntity.toDomain(): EmergencyContact {
            return EmergencyContact(
                id = id,
                name = name,
                phoneNumber = phoneNumber,
                relationship = relationship,
                priority = priority,
                isActive = isActive
            )
        }

        fun EmergencyContact.toEntity(): EmergencyContactEntity {
            return EmergencyContactEntity(
                id = id,
                name = name,
                phoneNumber = phoneNumber,
                relationship = relationship,
                priority = priority,
                isActive = isActive
            )
        }
    }
}
