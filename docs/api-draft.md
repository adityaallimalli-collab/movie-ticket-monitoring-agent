# API Draft

Early REST API plan for the backend.

## Movie Tracking

### Create Tracking

`POST /api/trackings`

```json
{
  "movieName": "Coolie",
  "location": "Vijayawada",
  "preferredTheatre": "PVP",
  "preferredShowTime": "Evening",
  "preferredSeats": "F7,F8"
}
```

### List Trackings

`GET /api/trackings`

### Get Tracking

`GET /api/trackings/{id}`

### Update Tracking

`PUT /api/trackings/{id}`

### Pause Tracking

`PATCH /api/trackings/{id}/pause`

### Resume Tracking

`PATCH /api/trackings/{id}/resume`

### Delete Tracking

`DELETE /api/trackings/{id}`

## Check Logs

### List All Check Logs

`GET /api/checks`

### List Check Logs For Tracking

`GET /api/trackings/{id}/checks`

## Notifications

### List Notification History

`GET /api/notifications`

### List Notifications For Tracking

`GET /api/trackings/{id}/notifications`

