// Framework self-check for android_automation: compiles everything (main, UI tests, unit tests) and runs the unit
// suite (testng/unit.xml). No phone or Appium is used, so it is safe to run on every push.
//
// Jenkins setup: a Pipeline job ("Pipeline script from SCM") on this repository, script path "Jenkinsfile",
// triggered by SCM polling or a webhook. Runs on the 'android-phone' node only because that PC already has JDK 17
// and Maven (the same toolchain Jenkinsfile.qa in the app repo uses there); any node with both works.

pipeline {
    agent { label 'android-phone' }

    options {
        timeout(time: 15, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '30'))
        disableConcurrentBuilds()
    }

    stages {
        stage('Unit suite') {
            steps {
                powershell '''
                    $ErrorActionPreference = 'Stop'
                    $env:JAVA_HOME = 'C:\\Program Files\\Java\\jdk-17'
                    # test-compile builds the UI tests too, so a broken screen or test class fails here, not on the phone.
                    mvn -B test -Dsuite=unit
                    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
                '''
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: 'target/surefire-reports/TEST-*.xml'
            archiveArtifacts artifacts: 'target/surefire-reports/testng-results.xml', allowEmptyArchive: true
        }
    }
}
