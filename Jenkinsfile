// CI pipeline of the achat microservices (Phase 9, #80).
// Jenkins job "achat-microservices" (Pipeline script from SCM, branch development), started with "Build Now".
// Runs on the custom Jenkins image (toolchain/jenkins/Dockerfile): Jenkins' own JDK 21 builds the project through
// the repository's Maven wrapper; the docker CLI uses the host's daemon (later stages).
//
//   CHECKOUT GIT -> BUILD + UNIT TESTS (the 7 Maven modules, JUnit + JaCoCo) -> MVN SONARQUBE -> QUALITY GATE
//
// Not in this project (Phase 9 decisions): GitHub webhook, Nexus, e-mails, CD.

pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        timeout(time: 45, unit: 'MINUTES')
        timestamps()
        buildDiscarder(logRotator(numToKeepStr: '15'))
    }

    // No webhook in this project: builds start with "Build Now". Fallback if automatic builds are wanted one day:
    // triggers { pollSCM('H/5 * * * *') }

    environment {
        // Same business time zone as the PC and the containers (-Duser.timezone=Africa/Tunis): tests that build dates
        // from "now" see the same day as on the PC. The JVMs started by Maven read TZ.
        TZ = 'Africa/Tunis'
        // Memory: Jenkins (~750 MiB), the Maven JVM and one forked test JVM share the container's 3 GB (mem_limit)
        MAVEN_OPTS = '-Xmx512m'
        // Heap of the forked test JVMs (root pom: <argLine>@{argLine} ${surefire.jvm.args}</argLine>)
        SUREFIRE_JVM_ARGS = '-Xmx512m'
    }

    stages {

        stage('CHECKOUT GIT') {
            steps {
                checkout scm
                sh 'git log -1 --format="%h %an %ad %s" --date=short'
            }
        }

        stage('BUILD + UNIT TESTS') {
            steps {
                // The whole reactor: config-server, eureka-server, gateway-service and the 4 business services.
                // clean verify = compile, unit + integration tests (H2, WireMock, embedded Axon: no external service),
                // JaCoCo report per module (target/site/jacoco/jacoco.xml, read by Sonar), executable jars.
                sh './mvnw -B -ntp -Dsurefire.jvm.args="$SUREFIRE_JVM_ARGS" clean verify'
            }
            post {
                always {
                    junit testResults: '*/target/surefire-reports/TEST-*.xml', allowEmptyResults: false
                    archiveArtifacts artifacts: '*/target/site/jacoco/**', allowEmptyArchive: true
                }
            }
        }

        stage('MVN SONARQUBE') {
            environment {
                // The scanner engine runs inside the Maven JVM and analyses the 7 modules: more heap than the build
                // (no test JVM runs at the same time)
                MAVEN_OPTS = '-Xmx1g'
            }
            steps {
                // "SonarQube" = server configured in Manage Jenkins > System (URL http://sonarqube:9000 + sonar-token).
                // One analysis for the 7 modules, on the classes and JaCoCo reports of the previous stage.
                withSonarQubeEnv('SonarQube') {
                    sh './mvnw -B -ntp sonar:sonar -Dsonar.projectKey=achat-microservices -Dsonar.projectName=achat-microservices'
                }
            }
        }

        stage('QUALITY GATE') {
            steps {
                // SonarQube calls back http://jenkins:8080/sonarqube-webhook/ when the analysis is processed
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }
    }

    post {
        // "cleanup" runs last, after every other post condition: the workspace (sources, target/ folders) is removed;
        // the Maven repository (~/.m2 in jenkins_home) stays as the dependency cache
        cleanup {
            cleanWs()
        }
    }
}
