
pipeline {
    agent any

    tools {
        jdk 'JDK17'
        maven 'M2_HOME'
    }

    environment {
        DOCKERHUB_USER = 'hanen66'
        IMAGE = "${DOCKERHUB_USER}/student-management"
        K8S_NS = '5cc1-g1'
    }

    triggers {
        pollSCM('H/5 * * * *')
    }

    stages {

        stage('Git') {
            steps {
                checkout scm

                script {
                    env.BRANCHE = (env.GIT_BRANCH ?: 'main')
                        .replaceAll('^origin/', '')
                    env.TAG = "${env.BRANCHE}-${env.BUILD_NUMBER}"
                }

                bat 'git log -1 --pretty=format:"%%h - %%an : %%s"'
            }
        }

        stage('Version') {
            steps {
                script {
                    def pomVersion = bat(
                        returnStdout: true,
                        script: '@echo off\r\nmvn -q help:evaluate -Dexpression=project.version -DforceStdout'
                    ).trim()

                    if (env.BRANCHE == 'main') {
                        env.VERSION = pomVersion.replace('-SNAPSHOT', '') +
                                      '.' + env.BUILD_NUMBER

                        bat "mvn -B -q versions:set -DnewVersion=${env.VERSION} -DgenerateBackupPoms=false"
                    } else {
                        env.VERSION = pomVersion
                    }
                }

                echo "Version du livrable : ${env.VERSION}"
            }
        }

        stage('Build') {
            steps {
                bat 'mvn -B clean package -DskipTests'
            }
        }

        stage('Test unitaire et JaCoCo') {
            steps {
                bat 'mvn -B verify'
            }
            post {
                always {
                    junit 'target/surefire-reports/*.xml'
                }
            }
        }

        // TP6 - Validation de la configuration de supervision
        stage('Supervision : config') {
            steps {
                // Créer le dossier distant
                bat '''
                    "C:\\Windows\\System32\\OpenSSH\\ssh.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -p 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    vagrant@127.0.0.1 "mkdir -p ~/student-management/monitoring"
                '''

                // Transférer le contenu du dossier monitoring
                bat '''
                    "C:\\Windows\\System32\\OpenSSH\\scp.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -P 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    -r "%WORKSPACE%\\monitoring\\*" ^
                    vagrant@127.0.0.1:~/student-management/monitoring/
                '''

                // Vérifier Prometheus et les règles avec promtool dans Ubuntu
                // --user 0:0 corrige le problème de permission sur les fichiers montés
                bat '''
                    "C:\\Windows\\System32\\OpenSSH\\ssh.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -p 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    vagrant@127.0.0.1 "cd ~/student-management && docker run --rm --user 0:0 --entrypoint=promtool -v /home/vagrant/student-management/monitoring:/etc/prometheus:ro prom/prometheus:v2.53.0 check config /etc/prometheus/prometheus.yml && docker run --rm --user 0:0 --entrypoint=promtool -v /home/vagrant/student-management/monitoring:/etc/prometheus:ro prom/prometheus:v2.53.0 check rules /etc/prometheus/alert.rules.yml"
                '''
            }
        }

        stage('SonarQube Analysis') {
            when {
                expression {
                    env.BRANCHE == 'main'
                }
            }
            steps {
                withSonarQubeEnv('sonarqube') {
                    bat 'mvn -B sonar:sonar'
                }
            }
        }

        stage('Nexus') {
            steps {
                withCredentials([
                    usernamePassword(
                        credentialsId: 'nexus',
                        usernameVariable: 'NEXUS_USER',
                        passwordVariable: 'NEXUS_PASS'
                    )
                ]) {
                    bat 'mvn -B deploy -DskipTests -s settings-nexus.xml'
                }
            }
        }

        stage('Docker build') {
            steps {
                bat "docker -H \"npipe:////./pipe/dockerDesktopLinuxEngine\" build -t ${IMAGE}:${TAG} ."
            }
        }

        stage('Docker push') {
            steps {
                withCredentials([
                    usernamePassword(
                        credentialsId: 'dockerhub-credentials',
                        usernameVariable: 'DH_USER',
                        passwordVariable: 'DH_PASS'
                    )
                ]) {
                    bat 'echo %DH_PASS%| docker -H "npipe:////./pipe/dockerDesktopLinuxEngine" login -u %DH_USER% --password-stdin'

                    bat "docker -H \"npipe:////./pipe/dockerDesktopLinuxEngine\" push ${IMAGE}:${TAG}"

                    script {
                        if (env.BRANCHE == 'main') {
                            bat "docker -H \"npipe:////./pipe/dockerDesktopLinuxEngine\" tag ${IMAGE}:${TAG} ${IMAGE}:latest"
                            bat "docker -H \"npipe:////./pipe/dockerDesktopLinuxEngine\" push ${IMAGE}:latest"
                        }
                    }

                    bat 'docker -H "npipe:////./pipe/dockerDesktopLinuxEngine" logout'
                }
            }
        }

        stage('Test SSH Ubuntu') {
            when {
                expression { env.BRANCHE == 'main' }
            }
            steps {
                bat '''
                    "C:\\Windows\\System32\\OpenSSH\\ssh.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -p 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    vagrant@127.0.0.1 "whoami"
                '''
            }
        }

        stage('Déploiement Kubernetes') {
            when {
                expression {
                    env.BRANCHE == 'main'
                }
            }
            steps {
                bat """
                    "C:\\Windows\\System32\\OpenSSH\\ssh.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -p 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    vagrant@127.0.0.1 "cd ~/student-management && kubectl apply -n ${K8S_NS} -f k8s/mysql-secret.yaml -f k8s/app-configmap.yaml -f k8s/mysql.yaml && kubectl apply -n ${K8S_NS} -f k8s/app.yaml && kubectl set image -n ${K8S_NS} deployment/student-app student-app=${IMAGE}:${TAG} && kubectl rollout status -n ${K8S_NS} deployment/student-app --timeout=300s && kubectl get pods -n ${K8S_NS}"
                """
            }
        }

        // TP6 - Déploiement de Prometheus, Grafana et Node Exporter
        stage('Supervision : déploiement') {
            when {
                expression {
                    env.BRANCHE == 'main'
                }
            }
            steps {

                // Synchroniser les fichiers de monitoring vers Ubuntu
                bat '''
                    "C:\\Windows\\System32\\OpenSSH\\scp.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -P 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    -r "%WORKSPACE%\\monitoring\\*" ^
                    vagrant@127.0.0.1:~/student-management/monitoring/
                '''

                // Démarrer les services et recharger Prometheus
                bat '''
                    "C:\\Windows\\System32\\OpenSSH\\ssh.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -p 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    vagrant@127.0.0.1 "cd ~/student-management && docker compose -f monitoring/docker-compose.yml up -d && curl -fsS -X POST http://localhost:9090/-/reload"
                '''

                // Attendre que la cible Student App soit UP
                bat '''
                    "C:\\Windows\\System32\\OpenSSH\\ssh.exe" ^
                    -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                    -p 2222 ^
                    -o BatchMode=yes ^
                    -o StrictHostKeyChecking=no ^
                    vagrant@127.0.0.1 "for i in $(seq 1 30); do RESULT=$(curl -fsS 'http://localhost:9090/api/v1/query?query=up%7Bjob%3D%22student-app%22%7D'); if echo $RESULT | grep -q '\"1\"'; then echo 'Student App target UP'; exit 0; fi; sleep 10; done; echo 'Student App target still DOWN'; exit 1"
                '''

                // Ajouter une annotation Grafana
                withCredentials([
                    usernamePassword(
                        credentialsId: 'grafana',
                        usernameVariable: 'GRAFANA_USER',
                        passwordVariable: 'GRAFANA_PASS'
                    )
                ]) {
                    script {
                        def annotation = groovy.json.JsonOutput.toJson([
                            text: "Deployment Jenkins build ${env.BUILD_NUMBER}",
                            tags: ['deployment', 'student-management']
                        ])

                        def encoded = annotation.bytes.encodeBase64().toString()

                        bat """
                            "C:\\Windows\\System32\\OpenSSH\\ssh.exe" ^
                            -i "C:\\Windows\\System32\\config\\systemprofile\\.ssh\\vagrant_key" ^
                            -p 2222 ^
                            -o BatchMode=yes ^
                            -o StrictHostKeyChecking=no ^
                            vagrant@127.0.0.1 "echo ${encoded} | base64 -d | curl -fsS -u '%GRAFANA_USER%:%GRAFANA_PASS%' -H 'Content-Type: application/json' --data-binary @- http://localhost:3000/api/annotations"
                        """
                    }
                }
            }
        }
    }

    post {
        success {
            echo "Succès : version ${env.VERSION} sur Nexus, image ${IMAGE}:${TAG} sur Docker Hub."
            archiveArtifacts artifacts: 'target/*.jar', fingerprint: true
        }

        always {
            archiveArtifacts artifacts: 'target/site/jacoco/**', allowEmptyArchive: true
            bat "docker -H \"npipe:////./pipe/dockerDesktopLinuxEngine\" image rm -f ${IMAGE}:${TAG} || exit 0"
        }
    }
}
