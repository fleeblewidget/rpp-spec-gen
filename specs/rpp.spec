# RPP Domain CRUD Specification

## Overview

This specification defines the business logic for basic domain provisioning operations via RPP: Create, Read, Update, and Delete. It assumes a thin registry model with no separate registrant/contact data.

---

## Schema

### Domain

A domain object with the following properties:

```
Entity: Domain
  name: string (required, immutable, format: valid domain name)
  registrar: string (required, mutable, identifies the sponsoring registrar)
    - Set at creation time based on who created the domain
    - Can change if domain is transferred to another registrar
    - Determines authorization for future operations on the domain
  expiryDate: date (required, mutable, format: YYYY-MM-DD)
  status: Status (required, see Status enum below)
  createdAt: timestamp (system-generated, immutable)
  updatedAt: timestamp (system-generated, updated on each change)
```

### Status

A domain can be in one of these states:

```
Status Enum:
  Active        - Domain is registered and active
  Expired       - Domain has passed its expiry date
  Deleted       - Domain has been deleted and is no longer available
  PendingDelete - Domain is pending deletion (5-day window before permanent deletion)
```

### User

For this simple spec, we assume users have a role and, if they are registrars, have a registrar identifier they act as:

```
Entity: User
  id: string
  role: UserRole (see below)
  registrarId: string (only present if role = Registrar, the registrar identifier this user acts as)

UserRole Enum:
  Registrar      - Can create domains that will be owned by their registrarId,
                   can delete domains owned by their registrarId, 
                   can read any domain
  RegistryAdmin  - Can create domains on behalf of any registrar, 
                   can delete any domain, 
                   can read any domain
```

---

## Operations

### Operation: CreateDomain

**Description:** Create a new domain in the registry.

**Endpoint:** `POST /domains`

**Input:**
```
For Registrar users:
{
  name: string (required)
  duration: Duration (required, format: number + unit, e.g. "1y", "18m", "30d")
    - units: "d" (days), "m" (months, 30-day), "y" (years, 365-day)
}

For RegistryAdmin users:
{
  name: string (required)
  registrar: string (required, identifies which registrar will own the domain)
  duration: Duration (required, format: number + unit, e.g. "1y", "18m", "30d")
    - units: "d" (days), "m" (months, 30-day), "y" (years, 365-day)
}
```

**Output:**
```
{
  success: boolean
  domain: Domain (if successful)
  error: string (if unsuccessful)
}
```

**Preconditions:**
- Domain name does not already exist in registry
- Duration is valid (positive number, recognized unit)
- User role is Registrar OR RegistryAdmin
- If user is Registrar: registrar parameter must NOT be provided
- If user is RegistryAdmin: registrar parameter is required

**Effects:**
- New Domain object created with status = Active
- domain.registrar set to: user's registrar ID (if Registrar), or input registrar parameter (if RegistryAdmin)
- domain.expiryDate calculated as: now + duration
- createdAt and updatedAt set to current timestamp
- Audit log entry created

**Error Cases:**
- Domain already exists → Error: "Domain already exists"
- Invalid duration format → Error: "Duration format invalid. Expected format: number + unit (e.g., '1y', '18m', '30d')"
- Duration not positive → Error: "Duration must be positive"
- Registrar user provided registrar parameter → Error: "Registrar users cannot specify registrar parameter"
- RegistryAdmin user did not provide registrar parameter → Error: "RegistryAdmin must specify registrar parameter"
- Invalid registrar ID → Error: "Registrar ID not found" (TODO: Implement via RegistrarService validation)

**SLA:**
- Latency: 200ms
- Criticality: high

**Tests:**

Test: CreateDomainByRegistrar
```
given:
  user: {role: Registrar, registrarId: "registrar-1"}
  input: {name: "example.uk", duration: "1y"}
  current time: 2025-10-13

when: CreateDomain

then:
  success = true
  domain.name = "example.uk"
  domain.registrar = "registrar-1"
  domain.status = Active
  domain.expiryDate = "2026-10-13"
  auditLog contains CREATE event
```

Test: CreateDomainByAdminForOtherRegistrar
```
given:
  user: {role: RegistryAdmin}
  input: {name: "newdomain.uk", registrar: "registrar-2", duration: "18m"}
  current time: 2025-10-13

when: CreateDomain

then:
  success = true
  domain.registrar = "registrar-2"
  domain.expiryDate = "2027-04-13"
  auditLog contains CREATE event with admin user
```

Test: CreateDomainAlreadyExists
```
given:
  existing domain: "example.uk"
  user: {role: Registrar, registrarId: "registrar-1"}
  input: {name: "example.uk", duration: "1y"}

when: CreateDomain

then:
  success = false
  error = "Domain already exists"
```

Test: CreateDomainInvalidDuration
```
given:
  user: {role: Registrar, registrarId: "registrar-1"}
  input: {name: "newdomain.uk", duration: "invalid"}

when: CreateDomain

then:
  success = false
  error = "Duration format invalid. Expected format: number + unit (e.g., '1y', '18m', '30d')"
```

Test: CreateDomainRegistrarProvidedRegistrarParam
```
given:
  user: {role: Registrar, registrarId: "registrar-1"}
  input: {name: "newdomain.uk", registrar: "registrar-2", duration: "1y"}

when: CreateDomain

then:
  success = false
  error = "Registrar users cannot specify registrar parameter"
```

Test: CreateDomainAdminMissingRegistrarParam
```
given:
  user: {role: RegistryAdmin}
  input: {name: "newdomain.uk", duration: "1y"}

when: CreateDomain

then:
  success = false
  error = "RegistryAdmin must specify registrar parameter"
```

---

### Operation: ReadDomain

**Description:** Retrieve domain information.

**Endpoint:** `GET /domains/{name}`

**Input:**
```
{
  name: string (domain name to retrieve)
}
```

**Output:**
```
{
  success: boolean
  domain: Domain (if successful)
  error: string (if unsuccessful)
}
```

**Preconditions:**
- Domain exists
- User is RegistryAdmin OR user is Registrar managing this domain

**Effects:**
- None (read-only operation)

**Error Cases:**
- Domain not found → Error: "Domain not found"
- Unauthorized → Error: "User not authorized to view this domain"

**SLA:**
- Latency: 100ms
- Criticality: high
- Note: Read operation, should be optimized for speed

**Tests:**

Test: ReadDomainSuccessByAdmin
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: Active}
  user: {role: RegistryAdmin}

when: ReadDomain("example.uk")

then:
  success = true
  domain.name = "example.uk"
  domain.status = Active
```

Test: ReadDomainSuccessByRegistrar
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: Active}
  user: {role: Registrar}

when: ReadDomain("example.uk")

then:
  success = true
  domain.name = "example.uk"
```

Test: ReadDomainNotFound
```
given:
  user: {role: RegistryAdmin}

when: ReadDomain("nonexistent.uk")

then:
  success = false
  error = "Domain not found"
```

---

### Operation: CheckAvailability (Simple)

**Description:** Quick check if a domain name is available for registration.

**Endpoint:** `GET /domains/{name}/availability`

**Input:**
```
{
  name: string (required, domain name to check)
}
```

**Output:**
```
{
  available: boolean (true if domain can be registered)
}
```

**Preconditions:**
- User is authenticated (any role)
- Domain name is valid format

**Effects:**
- None (read-only operation, no state changes)

**Business Rules:**
- Returns available=true if:
  - Domain does not exist in registry, OR
  - Domain status is Deleted
- Returns available=false if:
  - Domain exists with status: Active, Expired, or PendingDelete

**Error Cases:**
- Invalid domain name format → 400 Bad Request with error message
- User not authenticated → 401 Unauthorized

**SLA:**
- Latency: 20ms
- Criticality: high
- Note: Simple availability checks must be very fast for bulk operations

**Tests:**

Test: CheckAvailabilitySimpleForAvailableDomain
```
given:
  domain "newdomain.uk" does not exist in registry
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/newdomain.uk/availability

then:
  status code = 200 OK
  response = {available: true}
```

Test: CheckAvailabilitySimpleForUnavailableDomain
```
given:
  existing domain: {name: "example.uk", status: Active}
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/example.uk/availability

then:
  status code = 200 OK
  response = {available: false}
```

---

### Operation: CheckOperationAvailability (Detailed)

**Description:** Check if a specific operation can be performed on a domain, including pricing and detailed reasons.

**Endpoint:** `GET /domains/{name}/operation-check?operation={operation}`

**Input:**
```
{
  name: string (required, domain name to check)
  operation: string (required, query parameter: "CREATE", "RESTORE", "RENEW", "DELETE")
  user: User (from authentication headers)
}
```

**Output:**
```
{
  canPerform: boolean (true if operation can be performed)
  operation: string (the operation that was checked, e.g., "CREATE")
  name: string (the domain name that was checked)
  price: {
    amount: number (operation price)
    currency: string (e.g., "GBP")
  }
  reason: string (optional, explanation if operation cannot be performed)
}
```

**Preconditions:**
- User is authenticated (any role)
- Domain name is valid format
- Operation parameter is valid ("CREATE", "RESTORE", "RENEW", "DELETE")

**Effects:**
- None (read-only operation, no state changes)

**Business Rules:**

**For operation=CREATE:**
- canPerform=true if domain does not exist OR domain status is Deleted
- canPerform=false if domain exists with status: Active, Expired, or PendingDelete
- Price: £10.00 GBP

**For operation=RESTORE:**
- canPerform=true if:
  - Domain exists AND
  - Domain status is PendingDelete AND
  - User is owning registrar (user.registrarId = domain.registrar) OR user is RegistryAdmin
- canPerform=false otherwise
- Price: £15.00 GBP
- Reason if false: "Domain is not in PendingDelete status" OR "User not authorized to restore this domain"

**For operation=RENEW:**
- canPerform=true if:
  - Domain exists AND
  - Domain status is Active AND
  - User is owning registrar (user.registrarId = domain.registrar) OR user is RegistryAdmin
- canPerform=false otherwise
- Price: £10.00 GBP
- Reason if false: "Domain not found" OR "Domain is not Active" OR "User not authorized to renew this domain"

**For operation=DELETE:**
- canPerform=true if:
  - Domain exists AND
  - Domain status is Active AND
  - User is owning registrar (user.registrarId = domain.registrar) OR user is RegistryAdmin
- canPerform=false otherwise
- Price: £0.00 GBP (free operation)
- Reason if false: "Domain not found" OR "Domain is not Active" OR "User not authorized to delete this domain"

**Error Cases:**
- Invalid domain name format → 400 Bad Request with error message
- Missing operation parameter → 400 Bad Request: "Operation parameter required"
- Invalid operation parameter → 400 Bad Request: "Unsupported operation: {operation}"
- User not authenticated → 401 Unauthorized

**SLA:**
- Latency: 50ms
- Criticality: high
- Note: More detailed than simple availability check, includes pricing calculation and authorization

**Tests:**

Test: CheckOperationCreateForAvailableDomain
```
given:
  domain "newdomain.uk" does not exist in registry
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/newdomain.uk/operation-check?operation=CREATE

then:
  canPerform = true
  operation = "CREATE"
  name = "newdomain.uk"
  price.amount = 10.00
  price.currency = "GBP"
  reason = null
```

Test: CheckOperationRestoreForPendingDeleteDomain
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: PendingDelete}
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/example.uk/operation-check?operation=RESTORE

then:
  canPerform = true
  operation = "RESTORE"
  name = "example.uk"
  price.amount = 15.00
  price.currency = "GBP"
  reason = null
```

Test: CheckOperationRestoreForActiveDomain
```
given:
  existing domain: {name: "example.uk", status: Active}
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/example.uk/operation-check?operation=RESTORE

then:
  canPerform = false
  operation = "RESTORE"
  name = "example.uk"
  price.amount = 15.00
  price.currency = "GBP"
  reason = "Domain is not in PendingDelete status"
```

Test: CheckOperationRestoreUnauthorized
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: PendingDelete}
  user: {role: Registrar, registrarId: "registrar-2"}

when: GET /domains/example.uk/operation-check?operation=RESTORE

then:
  canPerform = false
  operation = "RESTORE"
  name = "example.uk"
  price.amount = 15.00
  price.currency = "GBP"
  reason = "User not authorized to restore this domain"
```

Test: CheckOperationRenewForActiveDomain
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: Active}
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/example.uk/operation-check?operation=RENEW

then:
  canPerform = true
  operation = "RENEW"
  name = "example.uk"
  price.amount = 10.00
  price.currency = "GBP"
  reason = null
```

Test: CheckOperationRenewForDeletedDomain
```
given:
  existing domain: {name: "example.uk", status: Deleted}
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/example.uk/operation-check?operation=RENEW

then:
  canPerform = false
  operation = "RENEW"
  name = "example.uk"
  price.amount = 10.00
  price.currency = "GBP"
  reason = "Domain is not Active"
```

Test: CheckOperationDeleteForActiveDomain
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: Active}
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/example.uk/operation-check?operation=DELETE

then:
  canPerform = true
  operation = "DELETE"
  name = "example.uk"
  price.amount = 0.00
  price.currency = "GBP"
  reason = null
```

Test: CheckOperationDeleteUnauthorized
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: Active}
  user: {role: Registrar, registrarId: "registrar-2"}

when: GET /domains/example.uk/operation-check?operation=DELETE

then:
  canPerform = false
  operation = "DELETE"
  name = "example.uk"
  price.amount = 0.00
  price.currency = "GBP"
  reason = "User not authorized to delete this domain"
```

Test: CheckOperationWithInvalidOperation
```
given:
  domain "example.uk" exists
  user: {role: Registrar, registrarId: "registrar-1"}

when: GET /domains/example.uk/operation-check?operation=TRANSFER

then:
  status code = 400 Bad Request
  error = "Unsupported operation: TRANSFER"
```

---

### Operation: UpdateDomain

**Description:** Update domain properties (currently only expiry date can be updated).

**Endpoint:** `PATCH /domains/{name}`

**Input:**
```
{
  name: string (required, domain to update)
  expiryDate: date (optional, new expiry date)
}
```

**Output:**
```
{
  success: boolean
  domain: Domain (if successful)
  error: string (if unsuccessful)
}
```

**Preconditions:**
- Domain exists
- Domain status is Active (cannot update deleted or expired domains)
- User is Registrar managing this domain OR RegistryAdmin
- If expiryDate provided: must be in the future

**Effects:**
- Domain.expiryDate updated to new value
- Domain.updatedAt set to current timestamp
- Audit log entry created

**Error Cases:**
- Domain not found → Error: "Domain not found"
- Domain status not Active → Error: "Cannot update domain with status: {status}"
- Expiry date in past → Error: "Expiry date must be in the future"
- Unauthorized → Error: "User not authorized to update this domain"

**SLA:**
- Latency: 200ms
- Criticality: high

**Tests:**

Test: UpdateDomainSuccess
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: Active, expiryDate: "2025-01-01"}
  user: {role: Registrar, registrarId: "registrar-1"}
  input: {name: "example.uk", expiryDate: "2027-06-01"}

when: UpdateDomain

then:
  success = true
  domain.expiryDate = "2027-06-01"
  domain.updatedAt = current timestamp
  auditLog contains UPDATE event
```

Test: UpdateDeletedDomain
```
given:
  existing domain: {name: "example.uk", status: Deleted}
  user: {role: Registrar, registrarId: "registrar-1"}
  input: {name: "example.uk", expiryDate: "2027-06-01"}

when: UpdateDomain

then:
  success = false
  error = "Cannot update domain with status: Deleted"
```

Test: UpdateDomainExpiryInPast
```
given:
  existing domain: {name: "example.uk", status: Active}
  user: {role: Registrar, registrarId: "registrar-1"}
  input: {name: "example.uk", expiryDate: "2020-01-01"}

when: UpdateDomain

then:
  success = false
  error = "Expiry date must be in the future"
```

---

### Operation: RenewDomain

**Description:** Renew a domain by extending its expiry date based on a duration.

**Endpoint:** `POST /domains/{name}/renew`

**Input:**
```
{
  name: string (required, domain to renew)
  duration: Duration (required, format: number + unit, e.g. "1y", "18m", "30d")
    - units: "d" (days), "m" (months, 30-day), "y" (years, 365-day)
}
```

**Output:**
```
{
  success: boolean
  domain: Domain (if successful)
  error: string (if unsuccessful)
}
```

**Preconditions:**
- Domain exists
- Domain status is Active (cannot renew deleted or expired domains)
- User is Registrar managing this domain OR RegistryAdmin
- Duration is valid (positive number, recognized unit)

**Effects:**
- domain.expiryDate calculated as: current expiryDate + duration
- domain.updatedAt set to current timestamp
- Audit log entry created

**Error Cases:**
- Domain not found → Error: "Domain not found"
- Domain status not Active → Error: "Cannot renew domain with status: {status}"
- Invalid duration format → Error: "Duration format invalid. Expected format: number + unit (e.g., '1y', '18m', '30d')"
- Duration not positive → Error: "Duration must be positive"
- Unauthorized → Error: "User not authorized to renew this domain"

**SLA:**
- Latency: 200ms
- Criticality: high

**Tests:**

Test: RenewDomainSuccess
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: Active, expiryDate: "2025-10-13"}
  user: {role: Registrar}
  input: {name: "example.uk", duration: "1y"}
  current time: 2025-10-13

when: RenewDomain

then:
  success = true
  domain.expiryDate = "2026-10-13"
  domain.updatedAt = current timestamp
  auditLog contains RENEW event
```

Test: RenewDomainDeleted
```
given:
  existing domain: {name: "example.uk", status: Deleted}
  user: {role: Registrar}
  input: {name: "example.uk", duration: "1y"}

when: RenewDomain

then:
  success = false
  error = "Cannot renew domain with status: Deleted"
```

Test: RenewDomainInvalidDuration
```
given:
  existing domain: {name: "example.uk", status: Active}
  user: {role: Registrar}
  input: {name: "example.uk", duration: "invalid"}

when: RenewDomain

then:
  success = false
  error = "Duration format invalid. Expected format: number + unit (e.g., '1y', '18m', '30d')"
```

---

### Operation: DeleteDomain

**Description:** Delete a domain, moving it to PendingDelete status.

**Endpoint:** `DELETE /domains/{name}`

**Input:**
```
{
  name: string (required, domain to delete)
}
```

**Output:**
```
{
  success: boolean
  domain: Domain (if successful)
  error: string (if unsuccessful)
}
```

**Preconditions:**
- Domain exists
- Domain status is Active (cannot delete already-deleted domains)
- User is Registrar managing this domain OR RegistryAdmin

**Effects:**
- Domain.status changed from Active to PendingDelete
- Domain.updatedAt set to current timestamp
- Audit log entry created
- Note: Domain is not immediately deleted; it enters a 5-day grace period before permanent deletion

**Error Cases:**
- Domain not found → Error: "Domain not found"
- Domain already deleted → Error: "Cannot delete domain with status: {status}"
- Unauthorized → Error: "User not authorized to delete this domain"

**SLA:**
- Latency: 200ms
- Criticality: high

**Tests:**

Test: DeleteDomainSuccess
```
given:
  existing domain: {name: "example.uk", status: Active}
  user: {role: Registrar, registrarId: "registrar-1"}

when: DeleteDomain("example.uk")

then:
  success = true
  domain.status = PendingDelete
  domain.updatedAt = current timestamp
  auditLog contains DELETE event
```

Test: DeleteAlreadyDeletedDomain
```
given:
  existing domain: {name: "example.uk", status: PendingDelete}
  user: {role: Registrar, registrarId: "registrar-1"}

when: DeleteDomain("example.uk")

then:
  success = false
  error = "Cannot delete domain with status: PendingDelete"
```

---

### Operation: RestoreDomain

**Description:** Restore a domain that is in PendingDelete status back to Active status. This is essentially an undo of the delete operation.

**Endpoint:** `POST /domains/{name}/restore`

**Input:**
```
{
  name: string (required, domain to restore)
}
```

**Output:**
```
{
  success: boolean
  domain: Domain (if successful)
  error: string (if unsuccessful)
}
```

**Preconditions:**
- Domain exists
- Domain status is PendingDelete (cannot restore domains in other states)
- User is Registrar managing this domain OR RegistryAdmin
- call: LocksService.canUpdate(domain, user)
  onFailure: "Domain updates prohibited by locks"

**Effects:**
- Domain.status changed from PendingDelete to Active
- Domain.updatedAt set to current timestamp
- Audit log entry created
- Note: Expiry date remains unchanged; domain restored to previous state

**Error Cases:**
- Domain not found → Error: "Domain not found"
- Domain status not PendingDelete → Error: "Cannot restore domain with status: {status}"
- Domain updates prohibited by locks → Error: "Domain updates prohibited by locks"
- Unauthorized → Error: "User not authorized to restore this domain"

**SLA:**
- Latency: 200ms
- Criticality: high

**Tests:**

Test: RestoreDomainSuccess
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: PendingDelete, expiryDate: "2026-01-01"}
  user: {role: Registrar, registrarId: "registrar-1"}
  LocksService.canUpdate returns: true

when: RestoreDomain("example.uk")

then:
  success = true
  domain.status = Active
  domain.expiryDate = "2026-01-01" (unchanged)
  domain.updatedAt = current timestamp
  auditLog contains RESTORE event
```

Test: RestoreDomainWrongStatus
```
given:
  existing domain: {name: "example.uk", status: Active}
  user: {role: Registrar, registrarId: "registrar-1"}

when: RestoreDomain("example.uk")

then:
  success = false
  error = "Cannot restore domain with status: Active"
```

Test: RestoreDomainUnauthorized
```
given:
  existing domain: {name: "example.uk", registrar: "registrar-1", status: PendingDelete}
  user: {role: Registrar, registrarId: "registrar-2"}

when: RestoreDomain("example.uk")

then:
  success = false
  error = "User not authorized to restore this domain"
```

Test: RestoreDomainBlockedByLocks
```
given:
  existing domain: {name: "example.uk", status: PendingDelete}
  user: {role: Registrar, registrarId: "registrar-1"}
  LocksService.canUpdate returns: false

when: RestoreDomain("example.uk")

then:
  success = false
  error = "Domain updates prohibited by locks"
```

---

## Authorization Rules

**Rule: RegistrarCanOnlyManageOwnDomains**

Description: Registrars can only manage (create, delete, renew) domains they own; RegistryAdmins can manage any domain. All users can read any domain.

```
enforcement:
  - when: operation in [create, delete, renew]
    if: user.role = Registrar
    then: domain.registrar must equal user's registrar ID
  - when: operation in [create, delete, renew]
    if: user.role = RegistryAdmin
    then: no restriction
  - when: operation = read
    then: all users can read
    # TODO: Add restrictions when host/contact support added (some data should be hidden from non-managing registrars)
```

---

---

## Non-Functional Requirements

### Audit Logging

All write operations (Create, Renew, Delete) generate audit log entries with:
- Timestamp
- User ID
- Operation (CREATE, RENEW, DELETE)
- Domain name
- Operation-specific details

Audit logs are immutable and retained for compliance purposes.

**RegistryAdmin Identification Rule:**

When a RegistryAdmin performs a write operation (create, renew, delete), the audit log details field must include the admin's user ID to distinguish admin actions from registrar actions.

```
When: user.role = RegistryAdmin AND operation IN [CREATE, RENEW, DELETE]
  Then: Append ", user: {user.id}" to audit log details field
  
Reasoning: 
  - RegistryAdmin can perform operations on any domain (any registrar)
  - Audit trail must clearly identify which admin performed the action
  - This distinguishes RegistryAdmin actions from registrar self-service actions
  - Critical for compliance and accountability
```

**Examples:**
- Registrar creates domain: `"Domain created with registrar: registrar-1"`
- RegistryAdmin creates domain: `"Domain created with registrar: registrar-2, user: admin-1"`
- Registrar renews domain: `"Domain renewed, new expiry: 2027-06-01"`
- RegistryAdmin renews domain: `"Domain renewed, new expiry: 2027-06-01, user: admin-1"`

---

## Future Considerations

1. **Domain Lifecycle**: Currently simplified. Real registry would have Expired, GracePeriod, etc.
2. **Statuses/Locks**: RegistryLock and other statuses not included in this simple version
3. **Contacts and Hosts**: This spec assumes thin registry. Adding contact and host support would require separate logic and would affect read authorization (some data should be hidden from non-managing registrars)
4. **Transfers**: Transfer operations not included in this simple version
5. **Batch Operations**: Currently single domain operations only
6. **Update Operation**: Not included in this version due to WG debate about renewal vs. update semantics. Renewal is implemented separately.