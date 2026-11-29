# 스마트 주차장 관리 시스템 작업 명세서 — 프론트엔드(차량 관리) 파트

| 항목 | 내용 |
|---|---|
| 작성자 | 곽경민 (2023240549) |
| 담당 영역 | 프론트엔드 및 차량 관리 |
| 담당 클래스 | `Vehicle`, `VehicleManager`, `ParkingUI`, `Main` |
| 문서 버전 | v0.1 (1차 작업 명세서) · 2026-11-29 |
| 연동 기준 | `SRS_backend.md` v0.2 (2026-11-27) |

## 목차
1. 개요
2. 전체 구조
3. 기능 요구사항
4. 비기능 요구사항
5. 유스케이스 명세
6. 데이터 규격
7. 클래스 설계
8. 인터페이스 규약
9. 테스트

---

## 1. 개요

### 1.1 목적
Java 콘솔을 이용하여 관리자가 차량 등록, 검색, 입출차, 주차 현황 및 기록·통계 조회를 수행할 수 있도록 한다. 차량 정보 관리와 사용자 입출력을 담당하며, 백엔드에서 반환한 처리 결과와 오류를 화면에 표시한다.

### 1.2 범위
| 구분 | 내용 |
|---|---|
| 프론트엔드 | 메뉴, 입력 검증, 차량 등록·검색·중복 검사, 백엔드 호출 및 결과 출력 |
| 백엔드 | 주차 칸 배정·반환, 입출차 기록, 요금 계산, 통계 |
| 범위 밖 | GUI, 파일·DB 저장, 할인·정기권, 차종별 요금 차등, 동시 사용자 처리 |

### 1.3 용어
- 관리자: 콘솔 메뉴를 통해 시스템을 사용하는 사람.
- 등록 차량: `VehicleManager`에 차량 번호와 종류가 저장된 차량. 등록과 입차는 별개이다.
- 주차 차량: 입차에 성공하고 아직 출차하지 않은 차량.

## 2. 전체 구조

### 2.1 구성
```mermaid
flowchart LR
    A[관리자] --> UI[ParkingUI]
    M[Main] --> UI
    M --> VM[VehicleManager]
    M --> PM[ParkingManager]
    UI --> VM
    UI --> PM
    PM --> VM
    VM --> V[Vehicle]
    PM --> R[ParkingRecord]
```
`Main`에서 생성한 동일한 `VehicleManager` 객체를 `ParkingUI`와 `ParkingManager`에 전달한다. 차량 관리는 `VehicleManager`, 주차 업무는 `ParkingManager`에 위임한다.

### 2.2 가정·제약·의존성
- Java 8 이상, `Scanner`, `Map`, `List`, `LocalDateTime`을 활용한다.
- 기본 주차 공간은 20칸이며 데이터는 실행 중 메모리에만 보관한다.
- 일반 실행에서는 현재 시각을 사용하고 시연을 위해 직접 시각 입력도 제공한다.
- 수업에서 제공하는 원본 `Vehicle.java`가 아직 확인되지 않았으므로 차량 클래스의 생성자와 getter는 1차 설계안이다. 원본 확인 후 백엔드와 함께 확정한다.

## 3. 기능 요구사항
ID 규칙: `FR-F`는 프론트엔드 기능, `TF`는 프론트엔드 테스트를 의미한다.

| ID | 요구사항 | 관련 메서드 | 테스트 |
|---|---|---|---|
| FR-F01 | 시작 시 메인 메뉴를 출력하고 종료 전까지 반복한다. | `run` | TF-01, TF-13 |
| FR-F02 | 차량 번호와 종류를 입력받아 차량을 등록한다. | `registerVehicle` | TF-02 |
| FR-F03 | 잘못된 번호나 빈 차종은 거부하고 중복 등록을 방지한다. | `registerVehicle`, `normalizePlate` | TF-03~05 |
| FR-F04 | 차량 번호로 등록 차량을 검색하고 미등록 여부를 안내한다. | `findVehicle` | TF-06 |
| FR-F05 | 등록 차량 전체 목록을 출력한다. | `getAllVehicles` | TF-07 |
| FR-F06 | 차량 번호와 시각을 받아 입차를 요청하고 배정 칸을 출력한다. | `handleEnter`, `enter` | TF-08 |
| FR-F07 | 출차 요청 후 주차 시간과 요금을 출력한다. | `handleExit`, `exit` | TF-09 |
| FR-F08 | 전체·잔여 칸 수 및 현재 주차 차량을 출력한다. | `showStatus` | TF-10 |
| FR-F09 | 전체 또는 차량별 기록과 누적 통계를 출력한다. | `showRecords` | TF-11 |
| FR-F10 | 잘못된 메뉴, 번호, 시각 또는 업무 예외를 안내하고 메뉴로 복귀한다. | `run`, `readTime` | TF-04, TF-12, TF-14 |
| FR-F11 | 종료 선택 시 정상 종료한다. | `run` | TF-13 |

### 3.1 메뉴 구성 (설계안)
```text
===== 스마트 주차장 관리 시스템 =====
1. 차량 등록
2. 차량 조회 (번호 검색 / 전체 목록)
3. 차량 입차
4. 차량 출차
5. 주차 현황 조회
6. 입출차 기록 및 통계 조회
0. 프로그램 종료
메뉴 선택:
```

## 4. 비기능 요구사항
| ID | 요구사항 | 확인 방법 |
|---|---|---|
| NFR-F01 | 잘못된 일반 사용자 입력으로 프로그램이 종료되지 않는다. | TF-04, TF-12, TF-14 |
| NFR-F02 | 차량 필드는 private으로 관리하며 차량 번호를 등록 후 변경하지 않는다. | 코드 리뷰 |
| NFR-F03 | 주차 공간 상태 및 요금을 UI에서 직접 수정하거나 재계산하지 않는다. | 코드 리뷰 |
| NFR-F04 | 차량 목록은 복사본으로 반환하며 등록 순서를 유지한다. | TF-07, TF-15 |
| NFR-F05 | 한글 메뉴와 오류 메시지를 제공하고 금액은 원, 시간은 분 단위로 표시한다. | 화면 확인 |

## 5. 유스케이스 명세

![전체 유스케이스 다이어그램](프로젝트%20명세서/usecase_example.png)

기존 백엔드 명세서의 UC 번호를 그대로 사용한다. UC-05(공간 배정), UC-06(요금 계산)은 각각 UC-03, UC-04에 포함되며 백엔드에서 수행한다.

### UC-01 차량 등록
| 항목 | 내용 |
|---|---|
| 액터 | 관리자 |
| 관련 요구사항 | FR-F02, FR-F03 |
| 사전조건 | 프로그램 실행 중 |
| 기본 흐름 | 1. 등록 메뉴 선택<br>2. 번호와 종류 입력<br>3. 입력 검증 및 중복 확인<br>4. 차량 저장 및 성공 메시지 출력 |
| 예외 흐름 | 번호 형식 오류, 빈 차종 또는 중복 번호이면 등록하지 않고 안내 후 메뉴 복귀 |
| 사후조건 | 성공 시 등록 차량 수 1 증가. 주차 공간은 변하지 않음 |

### UC-02 차량 조회
| 항목 | 내용 |
|---|---|
| 액터 | 관리자 |
| 관련 요구사항 | FR-F04, FR-F05 |
| 기본 흐름 | 조회 메뉴 선택 → 번호 검색 또는 전체 목록 선택 → 차량 번호와 종류 출력 |
| 예외 흐름 | 미등록 번호 또는 빈 목록이면 해당 사실을 안내 |
| 사후조건 | 데이터 변경 없음 |

### UC-03 ~ UC-08 프론트엔드 처리
| 유스케이스 | 입력 및 처리 | 출력 |
|---|---|---|
| UC-03 입차 | 차량 번호·시각 입력 → `enter` 호출 | 차량 번호, 배정 칸, 입차 시각 |
| UC-04 출차 | 차량 번호·시각 입력 → `exit` 호출 | 입출차 시각, 주차 시간, 요금 |
| UC-05 공간 배정 | UC-03 내부 백엔드 처리 | 배정된 칸 번호 |
| UC-06 요금 계산 | UC-04 내부 백엔드 처리 | 백엔드가 계산한 요금 |
| UC-07 주차 현황 | 현황 조회 요청 | 전체·사용·잔여 칸 수와 주차 중 차량 목록 |
| UC-08 기록·통계 | 전체 또는 차량 번호 선택 | 입출차 기록, 누적 출차 대수 및 전체 수입 |

UC-03과 UC-04에서 업무 예외 발생 시 백엔드 오류 메시지를 출력하고 메뉴로 복귀한다. 조회는 상태를 변경하지 않는다.

## 6. 데이터 규격

### 6.1 차량 및 입력 데이터 (1차 제안)
| 데이터 | Java 타입 | 규칙 | 예시 |
|---|---|---|---|
| 차량 번호 `plateNumber` | `String` | 앞뒤 공백 제거 후 숫자 2~3자리 + 한글 1자 + 숫자 4자리 | `12가3456`, `123나4567` |
| 차량 종류 `vehicleType` | `String` | 앞뒤 공백 제거 후 비어 있지 않은 문자열 | `승용차`, `SUV` |
| 등록 차량 목록 | `Map<String, Vehicle>` | 번호를 키로 사용, `LinkedHashMap`으로 등록 순서 유지 | `12가3456` → Vehicle |
| 메뉴 선택 | `String` | 정의된 메뉴 번호만 허용 | `1`, `0` |
| 입출차 시각 | `LocalDateTime` | 빈 입력은 현재 시각, 직접 입력은 `uuuu-MM-dd HH:mm` 형식의 유효한 날짜·시각 | `2026-12-01 09:00` |
| 요금 | `int` | 백엔드 반환값, 원 단위 | `3500` |
| 주차 시간 | `long` | 백엔드 반환값, 분 단위 | `75` |

차량 번호 정규식은 `^[0-9]{2,3}[가-힣][0-9]{4}$`로 제안한다. 프로젝트 내 일반 차량 번호를 위한 단순 검증이며 모든 실제 번호판 유형을 지원하는 것은 아니다. 번호 정규화는 등록·조회·입출차 요청에 동일하게 적용한다. 차종은 요금에 영향을 주지 않는다.

### 6.2 출력 규칙
- 날짜와 시각은 `uuuu-MM-dd HH:mm` 형식으로 출력한다.
- 출차하지 않은 기록은 출차 시각과 확정 요금을 `미출차` 및 `미정산`으로 표시한다.
- 주차 현황은 칸 번호 순, 기록은 입차 시각 순으로 출력한다(백엔드 반환 순서 유지).
- 요금 정책은 백엔드 명세서 6.2를 따르며 UI에서는 재계산하지 않는다.

## 7. 클래스 설계

### 7.1 클래스 다이어그램
기존 전체 클래스 다이어그램을 보완하는 프론트엔드 상세 설계이다. 백엔드 클래스는 연결에 필요한 메서드만 표시한다.

```mermaid
classDiagram
    direction TB
    class Main {
        +main(String[] args)$ void
    }
    class ParkingUI {
        -Scanner scanner
        -VehicleManager vehicleManager
        -ParkingManager parkingManager
        +ParkingUI(Scanner scanner, VehicleManager vehicleManager, ParkingManager parkingManager)
        +run() void
        -showMenu() void
        -handleRegister() void
        -handleSearch() void
        -handleEnter() void
        -handleExit() void
        -showStatus() void
        -showRecords() void
        -readTime() LocalDateTime
    }
    class VehicleManager {
        -Map~String, Vehicle~ vehicles
        +registerVehicle(String plateNumber, String vehicleType) boolean
        +findVehicle(String plateNumber) Vehicle
        +getAllVehicles() List~Vehicle~
        +normalizePlate(String plateNumber)$ String
    }
    class Vehicle {
        -String plateNumber
        -String vehicleType
        +Vehicle(String plateNumber, String vehicleType)
        +getPlateNumber() String
        +getVehicleType() String
    }
    class ParkingManager {
        +enter(String plateNumber, LocalDateTime entryTime) ParkingRecord
        +exit(String plateNumber, LocalDateTime exitTime) ParkingRecord
        +getCapacity() int
        +getAvailableCount() int
        +getParkedRecords() List~ParkingRecord~
        +getAllRecords() List~ParkingRecord~
        +getRecordsByPlate(String plateNumber) List~ParkingRecord~
        +getTotalExitCount() int
        +getTotalRevenue() long
    }
    class ParkingRecord
    class ParkingException
    Main ..> ParkingUI : 생성 및 실행
    Main ..> VehicleManager : 생성
    Main ..> ParkingManager : 생성
    ParkingUI --> VehicleManager : 등록 및 조회
    ParkingUI --> ParkingManager : 업무 요청
    VehicleManager "1" o-- "0..*" Vehicle
    ParkingManager --> VehicleManager : 등록 확인
    ParkingManager --> ParkingRecord
    ParkingRecord --> Vehicle
    ParkingUI ..> ParkingException : 처리
```

### 7.2 클래스별 책임
| 클래스 | 책임 |
|---|---|
| `Main` | 객체 생성 및 의존성 연결, 프로그램 실행 |
| `ParkingUI` | 콘솔 메뉴, 입력 검증, 요청 전달 및 결과 출력 |
| `VehicleManager` | 차량 등록·검색·중복 검사 및 목록 관리 |
| `Vehicle` | 차량 번호와 종류의 캡슐화 |

## 8. 인터페이스 규약

### 8.1 프론트엔드 제공 메서드
| 메서드 | 반환 및 계약 |
|---|---|
| `Vehicle(String plateNumber, String vehicleType)` | 유효한 차량 정보로 생성. 잘못된 입력은 `IllegalArgumentException` |
| `String getPlateNumber()` | 등록 차량 번호 반환 (백엔드 필수 계약) |
| `String getVehicleType()` | 차량 종류 반환 |
| `boolean registerVehicle(String plateNumber, String vehicleType)` | 성공 `true`, 중복 `false`, 형식 오류 `IllegalArgumentException`. 실패 시 데이터 유지 |
| `Vehicle findVehicle(String plateNumber)` | 등록 차량 반환, 미등록 또는 잘못된 번호이면 `null` (백엔드 필수 계약) |
| `List<Vehicle> getAllVehicles()` | 등록 순서의 복사 목록 반환, 없으면 빈 목록 |
| `static String normalizePlate(String plateNumber)` | 앞뒤 공백 제거 및 형식 확인, 잘못된 번호는 `IllegalArgumentException` |
| `void ParkingUI.run()` | 종료 선택까지 메뉴 반복 |

`findVehicle`은 형식 오류가 있을 때도 `null`을 반환하도록 내부에서 처리한다. 사용자에게 형식 오류를 안내하는 책임은 UI에 있다.

### 8.2 백엔드 호출 규약
`SRS_backend.md` 8.1~8.5의 계약을 사용한다.

| 호출 메서드 | 반환 타입 | UI 처리 |
|---|---|---|
| `enter(String, LocalDateTime)` | `ParkingRecord` | 배정 칸과 입차 시각 출력 |
| `exit(String, LocalDateTime)` | `ParkingRecord` | 주차 시간과 요금 출력 |
| `getCapacity()` | `int` | 전체 칸 수 |
| `getAvailableCount()` | `int` | 빈 칸 수 |
| `getParkedRecords()` | `List<ParkingRecord>` | 주차 중 차량 목록 |
| `getAllRecords()` | `List<ParkingRecord>` | 전체 기록 |
| `getRecordsByPlate(String)` | `List<ParkingRecord>` | 차량별 기록 |
| `getTotalExitCount()` | `int` | 누적 출차 대수 |
| `getTotalRevenue()` | `long` | 누적 수입 |

`ParkingRecord`는 `getVehicle()`, `getSpaceNumber()`, `getEntryTime()`, `getExitTime()`, `getFee()`, `isParked()`, `getParkedMinutes()`로 읽기만 한다. 주차 중 기록의 주차 시간 getter 동작은 백엔드에서 확정되기 전까지 사용하지 않는다. 사용 칸 수는 전체 칸 수에서 빈 칸 수를 빼서 표시한다. 통계는 차량별 기록 조회에서도 전체 주차장 기준임을 명시한다.

### 8.3 오류 처리
| 상황 | 처리 |
|---|---|
| 잘못된 메뉴 | 올바른 메뉴 번호 안내 |
| 잘못된 차량 번호·차종 | 입력 형식 안내, 저장 및 업무 호출 안 함 |
| 중복 등록 | 이미 등록된 차량입니다. |
| 미등록 차량 검색 | 등록되지 않은 차량입니다. |
| 잘못된 시각 | 형식 및 날짜 확인 안내, 업무 호출 안 함 |
| `NOT_REGISTERED`, `ALREADY_PARKED`, `LOT_FULL`, `NOT_PARKED`, `INVALID_TIME` | `ParkingException`을 catch하고 `getMessage()` 출력 후 메뉴 복귀 |
| 입력 종료(EOF) | 프로그램 정상 종료 |

### 8.4 객체 생성 및 연동 예시 (구현 전 설계)
```java
VehicleManager vehicleManager = new VehicleManager();
ParkingManager parkingManager = new ParkingManager(vehicleManager, 20);
try (Scanner scanner = new Scanner(System.in)) {
    ParkingUI ui = new ParkingUI(scanner, vehicleManager, parkingManager);
    ui.run();
}
```
```java
try {
    ParkingRecord record = parkingManager.exit(plateNumber, exitTime);
    System.out.println("주차 시간: " + record.getParkedMinutes() + "분");
    System.out.println("요금: " + record.getFee() + "원");
} catch (ParkingException e) {
    System.out.println(e.getMessage());
}
```

### 8.5 차량 등록 호출 순서
```mermaid
sequenceDiagram
    actor A as 관리자
    participant UI as ParkingUI
    participant VM as VehicleManager
    participant V as Vehicle
    A->>UI: 차량 번호 및 종류 입력
    UI->>VM: registerVehicle(plateNumber, vehicleType)
    alt 입력 형식 오류
        VM-->>UI: IllegalArgumentException
    else 중복 번호
        VM-->>UI: false
    else 정상 입력
        VM->>V: 차량 객체 생성
        VM->>VM: 등록 목록에 저장
        VM-->>UI: true
    end
    UI-->>A: 성공 또는 오류 메시지 출력
```

## 9. 테스트

### 9.1 기능 및 통합 테스트 계획
아래는 구현 후 검증할 기대 결과이며 실제 실행 결과가 아니다. 각 테스트는 독립적으로 준비하며 주차 칸 기본값은 20이다.

| ID | 상황 및 입력 | 기대 결과 |
|---|---|---|
| TF-01 | 프로그램 시작 | 메뉴 출력, 전체 20칸 및 빈 칸 20 확인 |
| TF-02 | `12가3456`, `승용차` 등록 | 등록 성공, 차량 검색 가능, 빈 칸 20 유지 |
| TF-03 | 같은 차량 번호 재등록 | 중복 안내, 기존 정보 유지 |
| TF-04 | `abc123`, 빈 번호 등록 | 형식 오류 안내, 등록되지 않음 |
| TF-05 | 정상 번호와 공백 차종 입력 | 차종 오류 안내, 등록되지 않음 |
| TF-06 | 등록 번호 및 미등록 번호 검색 | 각각 차량 정보 및 미등록 안내 출력 |
| TF-07 | 두 차량 등록 후 전체 조회 | 등록 순서로 두 차량 출력 |
| TF-08 | 등록 차량을 2026-12-01 09:00 입차 | 1번 칸 배정, 잔여 19칸 |
| TF-09 | TF-08 차량을 10:15 출차 | 75분, 3,500원, 잔여 20칸 |
| TF-10 | 두 차량 입차 후 현황 조회 | 전체 20, 사용 2, 잔여 18 및 차량 목록 |
| TF-11 | 입출차 완료 후 전체·차량별 기록 조회 | 해당 기록 및 전체 누적 통계 출력 |
| TF-12 | 메뉴 `abc`, `99`, 시각 `2026-02-30 09:00` 입력 | 오류 안내, 데이터 변경 없음 |
| TF-13 | 메뉴 `0` 또는 입력 종료 | 정상 종료 |
| TF-14 | 미등록·중복 입차, 만차, 미입차 출차, 역전 시각 요청 | 각 백엔드 오류 메시지 출력 및 메뉴 복귀 |
| TF-15 | 반환된 등록 목록을 clear 후 재조회 | 기존 등록 목록 유지 |

### 9.2 1차 설계 협의 항목
- 수업 제공 `Vehicle.java` 원본 확인 및 생성자/getter 이름 확정.
- 차량 번호 형식, 차종 입력 정책, 직접 시각 입력 방식에 대한 팀원 합의.
- 구현 완료 후 전체 UML과 실제 코드의 일치 여부 확인, 테스트 결과 기록 및 최상위 README 사용 설명서 작성.
