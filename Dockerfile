# Build stage — install Python deps
FROM python:3.12-slim AS builder

WORKDIR /build

# Install build tools only in the builder stage
RUN apt-get update && apt-get install -y --no-install-recommends \
    gcc \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir --prefix=/install -r requirements.txt


# Runtime stage — lean final image
FROM python:3.12-slim

# Install FFmpeg system-wide (much more reliable than imageio-ffmpeg in containers)
RUN apt-get update && apt-get install -y --no-install-recommends \
    ffmpeg \
    && rm -rf /var/lib/apt/lists/*

# Copy installed Python packages from builder
COPY --from=builder /install /usr/local

WORKDIR /app

# Copy app source
COPY app/ ./app/
COPY static/ ./static/
COPY run.py .
COPY requirements.txt .

# Pre-create runtime data directories
RUN mkdir -p data/uploads data/downloads data/converted

# Railway injects PORT; app reads it via YTMS_PORT (or falls back to 8000)
ENV YTMS_HOST=0.0.0.0

EXPOSE 8000

CMD ["python", "run.py"]
