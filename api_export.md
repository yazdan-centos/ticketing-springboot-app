# API Documentation

## CustomerController

---
### update

> BASIC

**Path:** /api/customers/{id}

**Method:** PUT


> REQUEST

**Path Params:**

| name | value | required | desc |
| ------------ | ------------ | ------------ | ------------ |
| id |  | YES |  |

**Query:**

| name | value | required | desc |
| ------------ | ------------ | ------------ | ------------ |
| id |  | NO |  |
| username |  | NO |  |
| fullName |  | NO |  |
| role |  | NO |  |
| customerId |  | NO |  |
| permissions[0] |  | NO |  |

**Headers:**

| name | value | required | desc |
| ------------ | ------------ | ------------ | ------------ |
| Content-Type | application/json | NO |  |

**Request Body:**

| name | type | desc |
| ------------ | ------------ | ------------ |
| name | string |  |
| contactName | string |  |
| phone | string |  |
| email | string |  |
| address | string |  |
| active | boolean |  |

**Request Demo:**

```json
{
  "name": "",
  "contactName": "",
  "phone": "",
  "email": "",
  "address": "",
  "active": false
}
```

> RESPONSE

**Body:**

| name | type | desc |
| ------------ | ------------ | ------------ |
| id | long |  |
| name | string |  |
| contactName | string |  |
| phone | string |  |
| email | string |  |
| address | string |  |
| active | boolean |  |
| createdAt | string |  |

**Response Demo:**

```json
{
  "id": 0,
  "name": "",
  "contactName": "",
  "phone": "",
  "email": "",
  "address": "",
  "active": false,
  "createdAt": ""
}
```
