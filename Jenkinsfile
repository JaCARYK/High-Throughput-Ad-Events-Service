/**
 * ═══════════════════════════════════════════════════════════════
 *  CI/CD Pipeline — Ad Events Service
 *
 *  WHY JENKINS (and not GitHub Actions)?
 *    Jenkins is the CI/CD tool listed in the Xbox Ads job requirements.
 *    This pipeline demonstrates: build → test → analyze → containerize → deploy.
 *
 *  PIPELINE STAGES:
 *    1. Build       → Compile Java source with Gradle
 *    2. Test        → Run unit + integration tests
 *    3. Load Test   → Run JMeter performance tests
 *    4. Docker      → Build & push container image
 *    5. Deploy      → Apply K8s manifests (staging → production)
 * ═══════════════════════════════════════════════════════════════
 */
pipeline {
    agent any

    environment {
        DOCKER_REGISTRY = 'your-registry.azurecr.io'
        IMAGE_NAME = 'ad-events-service'
        K8S_NAMESPACE = 'ad-events'
    }

    stages {

        // ── Stage 1: Build ──
        stage('Build') {
            steps {
                echo 'Compiling Java source with Gradle...'
                sh './gradlew clean build -x test'
            }
        }

        // ── Stage 2: Unit Tests ──
        stage('Test') {
            steps {
                echo 'Running unit and integration tests...'
                sh './gradlew test'
            }
            post {
                always {
                    // Publish test results to Jenkins dashboard
                    junit '**/build/test-results/test/*.xml'
                }
            }
        }

        // ── Stage 3: Performance Tests (JMeter) ──
        stage('Load Test') {
            steps {
                echo 'Running JMeter load tests...'
                // Start the service in the background
                sh 'nohup java -jar build/libs/*.jar &'
                sh 'sleep 15'  // Wait for Spring Boot to start

                // Run JMeter in non-GUI mode
                sh '''
                    jmeter -n \
                        -t jmeter/ad-events-load-test.jmx \
                        -l build/jmeter-results.jtl \
                        -e -o build/jmeter-report/
                '''
            }
            post {
                always {
                    // Archive JMeter report
                    archiveArtifacts artifacts: 'build/jmeter-report/**', allowEmptyArchive: true
                }
            }
        }

        // ── Stage 4: Docker Build & Push ──
        stage('Docker') {
            steps {
                echo 'Building Docker image...'
                sh "docker build -t ${DOCKER_REGISTRY}/${IMAGE_NAME}:${BUILD_NUMBER} ."
                sh "docker tag ${DOCKER_REGISTRY}/${IMAGE_NAME}:${BUILD_NUMBER} ${DOCKER_REGISTRY}/${IMAGE_NAME}:latest"

                echo 'Pushing to registry...'
                sh "docker push ${DOCKER_REGISTRY}/${IMAGE_NAME}:${BUILD_NUMBER}"
                sh "docker push ${DOCKER_REGISTRY}/${IMAGE_NAME}:latest"
            }
        }

        // ── Stage 5: Deploy to Kubernetes ──
        stage('Deploy') {
            steps {
                echo 'Deploying to Kubernetes...'
                // Update the image tag in the deployment
                sh """
                    kubectl set image deployment/ad-events-service \
                        ad-events-service=${DOCKER_REGISTRY}/${IMAGE_NAME}:${BUILD_NUMBER} \
                        -n ${K8S_NAMESPACE}
                """

                // Wait for rollout to complete
                sh "kubectl rollout status deployment/ad-events-service -n ${K8S_NAMESPACE} --timeout=120s"
            }
        }
    }

    post {
        success {
            echo 'Pipeline completed successfully!'
        }
        failure {
            echo 'Pipeline failed — check logs above.'
        }
    }
}
