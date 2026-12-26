package com.vehiclemanager.domain.model

enum class VehicleCategory { CAR, BIKE }

enum class FuelType { PETROL, DIESEL, CNG, ELECTRIC }

enum class VehicleStatus { ACTIVE, IN_WORKSHOP, PARKED, ARCHIVED }

enum class Role { OWNER, CONTRIBUTOR, VIEWER }

/** Declaration order is the display order. */
enum class DocType { INSURANCE, PUCC, TAX, FITNESS }

enum class LogCategory { SERVICE, ALIGNMENT, WASH, GENERAL }

enum class ComplianceStatus { VALID, EXPIRING_SOON, EXPIRED }

/** Result of an offline-first write: confirmed by the server, or waiting in the local cache. */
enum class WriteOutcome { SYNCED, QUEUED }
