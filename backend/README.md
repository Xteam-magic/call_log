# Backend + Web Dashboard

```bash
cd backend
python -m venv .venv
# Windows
.venv\Scripts\activate
# Linux/macOS
source .venv/bin/activate
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000
```

Dashboard: `http://SERVER_IP:8000/`

API:
- `GET /api/status`
- `GET /api/calls?limit=200`
- `POST /api/calls/batch`
- `POST /api/export-now`
- `GET /api/exports`
- `GET /api/exports/{file_name}`

Storage:
- `backend/calls.db`
- `backend/exports/*.xlsx`

The backend also creates an Excel snapshot every 3 hours while it is running.
