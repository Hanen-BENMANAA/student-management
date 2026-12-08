
pipeline {
    agent any

    tools {
        jdk 'JDK17'
        maven 'M2_HOME'
    }

    environment {
        DOCKERHUB_USER = 'hanen66'
        IMAGE = "${DOCKERHUB_USER}/student-management"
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

        stage('Docker build') {
            steps {
                bat "docker build -t ${IMAGE}:${TAG} ."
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
                    bat 'echo %DH_PASS%| docker login -u %DH_USER% --password-stdin'
                    bat "docker push ${IMAGE}:${TAG}"

                    script {
                        if (env.BRANCHE == 'main') {
                            bat "docker tag ${IMAGE}:${TAG} ${IMAGE}:latest"
                            bat "docker push ${IMAGE}:latest"
                        }
                    }

                    bat 'docker logout'
                }
            }
        }

        stage('Déploiement') {
            when {
                expression {
                    env.BRANCHE == 'main'
                }
            }
            steps {
                withEnv(['DOCKERHUB_USER=hanen66']) {
                    bat '"C:/Users/DELL/AppData/Local/Programs/DockerDesktop/resources/cli-plugins/docker-compose.exe" pull app'
                    bat '"C:/Users/DELL/AppData/Local/Programs/DockerDesktop/resources/cli-plugins/docker-compose.exe" up -d'
                }
            }
        }
    }

    post {
        success {
            archiveArtifacts artifacts: 'target/*.jar', fingerprint: true
        }

        always {
            archiveArtifacts artifacts: 'target/site/jacoco/**', allowEmptyArchive: true
            bat "docker image rm -f ${IMAGE}:${TAG} || exit 0"
        }
    }
}

