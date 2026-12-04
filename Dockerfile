FROM python:3.13-slim
WORKDIR /app
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 PORT=8100 SQLITE_PATH=/data/sima.sqlite
COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
COPY public ./public
RUN mkdir -p /data
COPY scripts/start.sh /app/start.sh
EXPOSE 8100
CMD ["sh", "/app/start.sh"]
