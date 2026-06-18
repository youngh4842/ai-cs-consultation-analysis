# CS AI 상담 분석 MVP 배포 방법

## 1. 로컬 개발 실행

```powershell
mvn spring-boot:run
```

접속:

```text
http://localhost:8080/
```

## 2. Docker 없이 jar로 실행

```powershell
mvn clean package
java -jar target/cs-ai-analysis-mvp-0.0.1-SNAPSHOT.jar
```

접속:

```text
http://localhost:8080/
```

## 3. Docker로 실행

Docker Desktop 설치 후:

```powershell
docker build -t cs-ai-analysis-mvp .
docker run --rm -p 8080:8080 --name cs-ai-analysis-mvp cs-ai-analysis-mvp
```

접속:

```text
http://localhost:8080/
```

## 4. 언제 Docker가 좋은가

- 다른 PC에서도 같은 방식으로 실행해야 할 때
- Java/Maven 설치 여부에 영향을 덜 받고 싶을 때
- 나중에 Oracle DB, Claude API Key, 백오피스 서버 등을 함께 묶을 때
- 클라우드나 사내 테스트 서버에 올릴 때

현재 MVP는 DB 없이 메모리 저장소로 동작하므로 Docker가 필수는 아닙니다.
다만 포트폴리오나 배포 시연용으로는 Dockerfile을 포함하는 편이 좋습니다.
