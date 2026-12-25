# Hospital Cash Claims Triage

Prototype that reads a claim, applies policy rules and decides the next step.
AI reads the discharge summary. Java rules decide. Only a person can reject.

## Run it
1. Install Java 21 and Ollama
2. ollama pull llama3.2:1b
3. mvnw.cmd spring-boot:run   (Mac/Linux: ./mvnw spring-boot:run)
4. Open http://localhost:8080 and press Process on each claim

## Tests
mvnw.cmd test

## Limits
Clean digital PDFs only, no OCR, no login. All sample data is synthetic.