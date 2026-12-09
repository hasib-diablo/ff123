"""Android bridge for the embedded DIABLO backend."""
import os
import asyncio


def start_server(app_data_dir, port=20000):
    os.makedirs(app_data_dir, exist_ok=True)
    data_dir = os.path.join(app_data_dir, "diablo-data")
    os.makedirs(data_dir, exist_ok=True)
    os.environ["DIABLO_DATA_DIR"] = data_dir
    os.environ["DIABLO_BASE_DIR"] = app_data_dir
    os.environ["DIABLO_WEB_HOST"] = "127.0.0.1"
    os.environ["PORT"] = str(int(port))
    from app import main
    asyncio.run(main())


def stop_server():
    try:
        import app
        app.request_shutdown()
    except Exception:
        pass
