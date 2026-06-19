package com.crime_report.worker;

/**
 * Worker mode uses the same fat JAR as the API with profile {@code worker}:
 * {@code java -jar app.jar --spring.profiles.active=local,worker}
 * <p>
 * Entry point: {@link com.crime_report.CrimeReportApplication} (see {@code application-worker.yml}).
 * Job polling: {@link JobWorkerRunner}.
 */
public final class WorkerApplication {

	private WorkerApplication() {
	}
}
