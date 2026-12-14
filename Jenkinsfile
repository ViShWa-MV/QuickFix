// Jenkinsfile — declarative pipeline for QuickFix.
// Jenkins reads this file from the root of every branch it scans.
// Syntax reference: https://www.jenkins.io/doc/book/pipeline/syntax/

pipeline {

    // WHERE the pipeline runs.
    // 'docker' runs every stage inside this container image, so the build
    // environment is the same on every run (Java 25 here, as the poms require).
    agent {
        docker {
            image 'eclipse-temurin:25-jdk'
        }
    }

    // Pipeline-wide settings.
    options {
        timestamps()                  // prefix every log line with a time
        timeout(time: 30, unit: 'MINUTES')  // abort a runaway build
        disableConcurrentBuilds()     // one build of this job at a time
    }

    // Variables available to every stage.
    environment {
        // The container runs as the Jenkins host user, which has no writable
        // home folder, so Maven's defaults (~/.m2) fail. Both settings below
        // point Maven at the workspace, which Jenkins mounts read-write:
        //   MAVEN_USER_HOME  = where mvnw stores the Maven distribution
        //   maven.repo.local = where downloaded dependencies are cached
        MAVEN_USER_HOME = "${WORKSPACE}/.m2"
        MAVEN_OPTS = "-Xmx1g -Dmaven.repo.local=${WORKSPACE}/.m2/repository"
    }

    stages {

        // A stage is a named block of work. It shows as one column in the UI.
        stage('Smoke test') {
            steps {
                // 'sh' runs a shell command on the agent.
                sh 'java -version'
                sh 'uname -a'
                echo "Build ${env.BUILD_NUMBER} on branch ${env.BRANCH_NAME}"
            }
        }

        // Download Maven once, before the parallel stages. Otherwise the three
        // builds race to install it into the same folder and collide.
        stage('Fetch Maven') {
            steps {
                sh './mvnw -B -v'
            }
        }

        stage('Compile backends') {
            // 'parallel' runs its child stages at the same time.
            parallel {
                stage('user-service') {
                    steps {
                        // -B = batch mode (no colour codes or prompts in logs)
                        sh './mvnw -B -f user-service/pom.xml -DskipTests compile'
                    }
                }
                stage('catalog-service') {
                    steps {
                        sh './mvnw -B -f catalog-service/pom.xml -DskipTests compile'
                    }
                }
                stage('booking-service') {
                    steps {
                        sh './mvnw -B -f booking-service/pom.xml -DskipTests compile'
                    }
                }
            }
        }

        stage('Frontend lint') {
            // 'when' decides whether the stage runs at all.
            // Here it runs only on the main branch, to keep feature builds fast.
            when {
                // beforeAgent true: check the condition BEFORE starting this
                // stage's Docker agent. Without it, Jenkins starts the agent
                // first, and a skipped stage still pays that cost (and can fail).
                beforeAgent true
                expression { env.BRANCH_NAME == 'main' }
            }
            // A stage can override the pipeline-level agent.
            // The JDK image has no npm, so this stage uses a Node image.
            agent {
                docker {
                    image 'node:22'
                }
            }
            steps {
                dir('QuickFix-FrontEnd') {   // run the steps inside this folder
                    sh 'npm ci'
                    sh 'npm run lint'
                }
            }
        }
    }

    // Runs after all stages, whatever the outcome.
    post {
        always {
            echo "Finished with result: ${currentBuild.currentResult}"
        }
        failure {
            echo 'The build failed. Open the Console Output for the failing stage.'
        }
    }
}
