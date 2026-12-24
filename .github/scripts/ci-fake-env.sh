# CI에서 앱을 켜 볼 때 쓰는 가짜 설정 값. 값이 없거나 형식이 틀리면 앱이 시작하지 못한다.
# source로 불러 쓴다. 실제 외부 시스템에서는 아무것도 할 수 없는 값이다.
export JWT_SECRET=ci-only-ci-only-ci-only-ci-only-0000
export KAKAO_APP_ID=0
export KAKAO_ADMIN_KEY=ci-only
export APPLE_CLIENT_IDS=ci.only.app
export APPLE_TEAM_ID=CIONLY0000
export APPLE_KEY_ID=CIONLY0000

# 개인 키는 저장소에 두지 않고 부를 때마다 만든다. 비밀 값 검사가 저장소의 키를 막는다.
# 대입과 export를 나눠야 키를 만드는 명령이 실패할 때 멈춘다.
APPLE_PRIVATE_KEY="$(openssl ecparam -name prime256v1 -genkey -noout \
    | openssl pkcs8 -topk8 -nocrypt -outform DER \
    | base64 -w0)"
export APPLE_PRIVATE_KEY

FIREBASE_CREDENTIALS="$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
    | jq -Rsc '{
        type: "service_account",
        project_id: "ci-only",
        private_key_id: "ci-only",
        private_key: .,
        client_email: "ci@only",
        client_id: "0"
    }')"
export FIREBASE_CREDENTIALS
