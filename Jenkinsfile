// CI pipeline of the achat microservices (Phase 9, #80, #82).
// Jenkins job "achat-microservices" (Pipeline script from SCM, branch development), started with "Build Now".
// Runs on the custom Jenkins image (toolchain/jenkins/Dockerfile): Jenkins' own JDK 21 builds the project through
// the repository's Maven wrapper; the docker CLI uses the host's daemon through the mounted socket.
//
//   CHECKOUT GIT -> BUILD + UNIT TESTS (the 7 Maven modules, JUnit + JaCoCo) -> MVN SONARQUBE -> QUALITY GATE
//   -> BUILDING OUR IMAGES (8 images in parallel; the front's Vitest tests run inside its build) -> SMOKE TEST
//   -> PUSH TO DOCKER HUB (<namespace>/achat-<module>:<build number> + latest)
// A failed stage stops the pipeline: after a failing test or quality gate, nothing is built or pushed.
//
// Not in this project (Phase 9 decisions): GitHub webhook, Nexus, e-mails, CD, Sonar for the front.

// #82: the 7 Spring Boot images, built as scripts/build-images.ps1 does (docker/service.Dockerfile, context = the
// module folder, only target/<module>.jar is sent). config-server and eureka-server do not read config-repo, where the
// liveness/readiness probes are enabled, so their health check uses /actuator/health.
// Script binding variables (no "def"): visible in every directive, including environment {} and post {}.
SERVICES = [
    [name: 'config-server',       port: 8888, health: '/actuator/health'],
    [name: 'eureka-server',       port: 8761, health: '/actuator/health'],
    [name: 'gateway-service',     port: 8090, health: '/actuator/health/liveness'],
    [name: 'produit-service',     port: 8091, health: '/actuator/health/liveness'],
    [name: 'fournisseur-service', port: 8092, health: '/actuator/health/liveness'],
    [name: 'operateur-service',   port: 8093, health: '/actuator/health/liveness'],
    [name: 'facture-service',     port: 8094, health: '/actuator/health/liveness'],
]
// Every image of a build: the 7 services + the Angular front (frontend/Dockerfile)
IMAGES = ['config-server', 'eureka-server', 'gateway-service', 'produit-service', 'fournisseur-service',
          'operateur-service', 'facture-service', 'frontend']

pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        // #82: 60 min (was 45): the first push uploads every layer of the 8 images to Docker Hub
        timeout(time: 60, unit: 'MINUTES')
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
        // #82: Docker Hub namespace (the account of the dockerhub-creds credential) and the tag of this build's images
        DOCKERHUB_NAMESPACE = 'alex077'
        IMAGE_TAG = "${env.BUILD_NUMBER}"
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

        stage('BUILDING OUR IMAGES') {
            steps {
                script {
                    // On the host's daemon (BuildKit; layer cache shared with the local builds): the 7 services from
                    // the jars tested above + the front, whose image build runs npm ci, the 44 Vitest tests and the
                    // production build (a failing front test fails this stage). Tagged <build number> and latest;
                    // the revision label ties each image to its commit.
                    def builds = [:]
                    SERVICES.each { svc ->
                        builds[svc.name] = {
                            sh "docker build -f docker/service.Dockerfile" +
                               " --build-arg MODULE=${svc.name} --build-arg PORT=${svc.port} --build-arg HEALTH_PATH=${svc.health}" +
                               ' --label org.opencontainers.image.revision=$GIT_COMMIT' +
                               " -t \$DOCKERHUB_NAMESPACE/achat-${svc.name}:\$IMAGE_TAG -t \$DOCKERHUB_NAMESPACE/achat-${svc.name}:latest" +
                               " --load ${svc.name}"
                        }
                    }
                    builds['frontend'] = {
                        sh 'docker build -f frontend/Dockerfile' +
                           ' --label org.opencontainers.image.revision=$GIT_COMMIT' +
                           ' -t $DOCKERHUB_NAMESPACE/achat-frontend:$IMAGE_TAG -t $DOCKERHUB_NAMESPACE/achat-frontend:latest' +
                           ' --load frontend'
                    }
                    builds.failFast = true
                    parallel builds
                }
                sh 'docker image ls --filter "reference=$DOCKERHUB_NAMESPACE/achat-*:$IMAGE_TAG" --format "{{.Repository}}:{{.Tag}}  {{.Size}}"'
            }
        }

        stage('SMOKE TEST') {
            steps {
                // The images really start: config-server (native backend, this commit's config-repo) and eureka-server
                // as containers on a private network, with the compose file's memory limit, until Docker reports them
                // healthy (their HEALTHCHECK). Jenkins uses the host's daemon, so a bind mount of the workspace would
                // name a path the daemon cannot see: config-repo is copied into the container (docker cp) instead.
                sh '''
                    NET="achat-ci-$BUILD_NUMBER"; CFG="ci-config-server-$BUILD_NUMBER"; EUR="ci-eureka-server-$BUILD_NUMBER"
                    docker network create "$NET" > /dev/null
                    docker create --name "$CFG" --network "$NET" -m 384m \
                        -e SPRING_PROFILES_ACTIVE=native -e CONFIG_REPO_LOCATION=file:/config-repo/ \
                        "$DOCKERHUB_NAMESPACE/achat-config-server:$IMAGE_TAG" > /dev/null
                    docker cp config-repo "$CFG":/config-repo
                    docker start "$CFG" > /dev/null
                    docker run -d --name "$EUR" --network "$NET" -m 384m "$DOCKERHUB_NAMESPACE/achat-eureka-server:$IMAGE_TAG" > /dev/null
                    for c in "$CFG" "$EUR"; do
                        i=0
                        while true; do
                            s=$(docker inspect -f '{{.State.Health.Status}}' "$c")
                            [ "$s" = healthy ] && break
                            i=$((i + 1))
                            if [ "$s" = unhealthy ] || [ "$i" -ge 60 ]; then
                                docker logs --tail 60 "$c"; echo "$c is $s"; exit 1
                            fi
                            sleep 3
                        done
                        echo "$c: healthy (about $((i * 3)) s), $(docker exec "$c" id)"
                    done
                    echo "config-server serves for produit-service: $(docker exec "$CFG" wget -qO- http://127.0.0.1:8888/produit-service/default | grep -o '"name":"[^"]*"' | tr '\\n' ' ')"
                    echo "eureka-server /actuator/health: $(docker exec "$EUR" wget -qO- http://127.0.0.1:8761/actuator/health)"
                    docker stats --no-stream --format '{{.Name}} {{.MemUsage}}' "$CFG" "$EUR"
                '''
            }
            post {
                always {
                    sh '''
                        docker rm -f "ci-config-server-$BUILD_NUMBER" "ci-eureka-server-$BUILD_NUMBER" > /dev/null 2>&1 || true
                        docker network rm "achat-ci-$BUILD_NUMBER" > /dev/null 2>&1 || true
                    '''
                }
            }
        }

        stage('PUSH TO DOCKER HUB') {
            environment {
                // Space-separated list for the shell loop
                IMAGE_NAMES = "${IMAGES.join(' ')}"
            }
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-creds',
                                                  usernameVariable: 'DH_USR',
                                                  passwordVariable: 'DH_PSW')]) {
                    // Per-build Docker config in the workspace (removed by cleanWs): the login never persists in
                    // jenkins_home. The pushed digest of each image is printed (both tags share it).
                    sh '''
                        export DOCKER_CONFIG="$WORKSPACE/.docker-config"
                        echo "$DH_PSW" | docker login -u "$DH_USR" --password-stdin
                        for m in $IMAGE_NAMES; do
                            docker push -q "$DOCKERHUB_NAMESPACE/achat-$m:$IMAGE_TAG"
                            docker push -q "$DOCKERHUB_NAMESPACE/achat-$m:latest"
                            echo "  pushed $(docker image inspect -f '{{index .RepoDigests 0}}' "$DOCKERHUB_NAMESPACE/achat-$m:$IMAGE_TAG")"
                        done
                        docker logout
                    '''
                }
            }
        }
    }

    post {
        // "cleanup" runs last, after every other post condition: the workspace (sources, target/ folders) is removed;
        // the Maven repository (~/.m2 in jenkins_home) stays as the dependency cache.
        // #82: the build-number tags are on Docker Hub; "latest" stays locally as the layer cache of the next build, and
        // the images it replaced (now untagged, labelled with this repository) are removed.
        cleanup {
            sh "for m in ${IMAGES.join(' ')}; do docker image rm \"\$DOCKERHUB_NAMESPACE/achat-\$m:\$IMAGE_TAG\" > /dev/null 2>&1 || true; done"
            sh "docker image prune -f --filter 'label=org.opencontainers.image.source=https://github.com/DivineSpeed/procurement-microservices' || true"
            cleanWs()
        }
    }
}
