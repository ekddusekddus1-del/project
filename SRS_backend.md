# 스마트 주차장 관리 시스템 작업 명세서 — 백엔드(주차장 관리) 파트

| 항목 | 내용 |
|---|---|
| 작성자 | 장민석 (2023245135) |
| 담당 영역 | 백엔드 및 주차장 관리 |
| 담당 클래스 | `ParkingManager`, `ParkingLot`, `ParkingSpace`, `ParkingRecord`, `ParkingFeeCalculator`, `ParkingException`, `ErrorCode` |
| 문서 버전 | v0.2 (초안, 유스케이스 다이어그램 추가) · 2026-11-27 |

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
이 문서는 스마트 주차장 관리 시스템 중 백엔드(주차장 관리 영역)가 해야 할 일, 다루는 데이터의 형식, 프론트엔드와 주고받는 메서드 규약을 정의한다. 프론트엔드 담당자는 이 문서만 보고 백엔드 메서드를 호출할 수 있어야 한다.

### 1.2 범위
| 구분 | 내용 |
|---|---|
| 백엔드가 하는 일 | 주차 칸 관리(배정·반환·잔여 확인), 입출차 처리, 주차 시간·요금 계산, 입출차 기록과 통계 |
| 프론트엔드가 하는 일 (참고) | 콘솔 메뉴와 입출력, 차량 등록·검색·중복 검사, 입력 형식 검사, 결과와 요금의 화면 출력 |
| 이번 프로젝트의 범위 밖 | 파일·DB 저장(프로그램을 끄면 데이터가 사라진다), 차종별 요금 차등, 할인·정기권, 여러 사용자의 동시 사용 |

### 1.3 용어
| 용어 | 뜻 |
|---|---|
| 주차 칸 | 차 한 대를 세우는 자리. 1번부터 번호를 붙인다 |
| 입차 / 출차 | 차가 주차장에 들어옴 / 나감 |
| 주차 기록 | 입차 한 번에 대한 기록 (차량, 칸 번호, 입차·출차 시각, 요금) |
| 만차 | 빈 칸이 하나도 없는 상태 |
| 주차 시간 | 입차 시각부터 출차 시각까지의 분 (초 이하는 버린다) |

## 2. 전체 구조

### 2.1 구성
프론트엔드의 `ParkingUI`는 백엔드의 창구인 `ParkingManager`만 호출한다. `ParkingManager`는 요청을 검사한 뒤 칸 관리는 `ParkingLot`, 요금은 `ParkingFeeCalculator`, 기록은 `ParkingRecord`에 맡긴다. 차량이 등록되어 있는지는 프론트엔드의 `VehicleManager`에 묻는다.

```mermaid
flowchart LR
    UI["ParkingUI<br/>(프론트엔드)"] -->|입출차·조회 요청| PM["ParkingManager<br/>(백엔드 창구)"]
    PM -->|등록 여부 확인| VM["VehicleManager<br/>(프론트엔드)"]
    PM --> LOT["ParkingLot · ParkingSpace<br/>칸 관리"]
    PM --> FEE["ParkingFeeCalculator<br/>요금 계산"]
    PM --> REC["ParkingRecord<br/>입출차 기록"]
```

### 2.2 가정·제약·의존성
- Java 8 이상의 `java.time`(`LocalDateTime`, `Duration`)을 사용한다.
- 모든 데이터는 메모리에만 저장한다.
- 전체 칸 수는 프로그램 시작 시 정하며, 기본값은 20칸이다.
- 백엔드는 현재 시각을 직접 읽지 않는다. 입차·출차 시각은 호출하는 쪽이 인자로 넘긴다. 현재 시각을 쓸지 사용자가 입력한 시각을 쓸지는 프론트엔드가 정한다. 이렇게 하면 테스트와 시연에서 "2시간 주차" 같은 상황을 기다리지 않고 재현할 수 있다.
- 차량 등록 여부는 `VehicleManager.findVehicle(String)`으로 확인한다. (8.3)
- `Vehicle`의 차량 번호는 `getPlateNumber()`로 읽는다고 가정한다. 실제 메서드 이름은 수업에서 제공한 `Vehicle.java`를 따른다.

## 3. 기능 요구사항
ID 규칙: `FR-P` = 주차장 관리(Parking) 기능. "관련 메서드"와 "테스트" 열은 요구사항 추적표 역할을 한다.

| ID | 요구사항 | 관련 메서드 | 테스트 |
|---|---|---|---|
| FR-P01 | 시스템은 시작할 때 정해진 수(기본 20)의 주차 칸을 만들고, 1번부터 번호를 붙인다. | `ParkingManager(...)`, `ParkingLot(int)` | T-01 |
| FR-P02 | 입차를 요청한 차량이 등록되어 있지 않으면 입차를 거부한다. (`NOT_REGISTERED`) | `enter` | T-05 |
| FR-P03 | 이미 주차 중인 차량이 다시 입차를 요청하면 거부한다. (`ALREADY_PARKED`) | `enter` | T-06 |
| FR-P04 | 빈 칸이 있으면 번호가 가장 작은 빈 칸을 자동으로 배정한다. | `enter`, `findEmptySpace` | T-02, T-11 |
| FR-P05 | 빈 칸이 없으면(만차) 입차를 거부한다. (`LOT_FULL`) | `enter` | T-07 |
| FR-P06 | 입차에 성공하면 차량·칸 번호·입차 시각을 기록하고, 그 기록을 돌려준다. | `enter` | T-02 |
| FR-P07 | 출차를 요청한 차량이 미등록이면 `NOT_REGISTERED`, 주차 중이 아니면 `NOT_PARKED`로 거부한다. | `exit` | T-08, T-09 |
| FR-P08 | 출차 시각이 입차 시각보다 빠르면 거부한다. (`INVALID_TIME`) | `exit` | T-10 |
| FR-P09 | 출차에 성공하면 주차 시간과 요금을 계산해 기록에 저장하고, 그 칸을 빈 칸으로 되돌린다. | `exit` | T-03 |
| FR-P10 | 요금은 6.2의 요금 규칙대로 계산한다. | `calculate` | T-13 ~ T-20 |
| FR-P11 | 전체 칸 수와 남은 빈 칸 수를 알려 준다. | `getCapacity`, `getAvailableCount` | T-01 ~ T-03 |
| FR-P12 | 현재 주차 중인 차량의 기록을 칸 번호 순으로 알려 준다. | `getParkedRecords` | T-04 |
| FR-P13 | 입출차 기록을 전체 또는 차량별로, 입차 시각 순으로 알려 준다. | `getAllRecords`, `getRecordsByPlate` | T-04 |
| FR-P14 | 누적 출차 대수와 누적 요금 수입을 알려 준다. | `getTotalExitCount`, `getTotalRevenue` | T-03 |

결과와 요금을 화면에 출력하는 일은 프론트엔드 요구사항에서 다룬다.

## 4. 비기능 요구사항
| ID | 요구사항 | 확인 방법 |
|---|---|---|
| NFR-P01 | 실패한 요청은 아무 상태도 바꾸지 않는다. 모든 검사를 마친 뒤에만 칸·기록·통계를 바꾼다. | T-05 ~ T-10에서 요청 전후 상태 비교 |
| NFR-P02 | 요금 기준값(기본 시간·요금, 추가 단위·요금)은 `ParkingFeeCalculator` 한 곳에만 둔다. 요금 정책이 바뀌면 이 클래스만 고친다. | 코드 리뷰 |
| NFR-P03 | 조회 메서드가 돌려주는 목록은 복사본이다. 받은 쪽이 목록을 고쳐도 백엔드 데이터는 바뀌지 않는다. | T-12 |
| NFR-P04 | 백엔드는 현재 시각을 직접 읽지 않고 인자로 받는다. | 코드 리뷰 |

## 5. 유스케이스 명세

![유스케이스 다이어그램](프로젝트%20명세서/usecase_example.png)

다이어그램의 유스케이스 번호는 UC-01 차량 등록, UC-02 차량 조회, UC-03 입차, UC-04 출차, UC-05 주차 공간 배정, UC-06 주차 요금 계산, UC-07 주차 현황 조회, UC-08 기록·통계 조회이다. 이 중 백엔드가 처리하는 유스케이스는 아래와 같으며, UC-05와 UC-06은 각각 입차·출차에 포함(include)된다.

### UC-03 입차
| 항목 | 내용 |
|---|---|
| 액터 | 관리자 |
| 포함(include) | UC-05 주차 공간 배정 (번호가 가장 작은 빈 칸을 고른다) |
| 관련 요구사항 | FR-P02 ~ FR-P06 |
| 사전조건 | 프로그램이 실행 중이다. |
| 기본 흐름 | 1. 관리자가 메뉴에서 입차를 고르고 차량 번호를 입력한다.<br>2. 시스템은 등록된 차량인지 확인한다.<br>3. 시스템은 그 차량이 이미 주차 중이 아닌지 확인한다.<br>4. 시스템은 번호가 가장 작은 빈 칸을 배정한다.<br>5. 시스템은 차량·칸 번호·입차 시각을 기록한다.<br>6. 시스템은 배정된 칸 번호를 보여 준다. |
| 예외 흐름 | 2a. 등록되지 않은 차량이면 `NOT_REGISTERED` 메시지를 보여 주고 메뉴로 돌아간다.<br>3a. 이미 주차 중이면 `ALREADY_PARKED` 메시지를 보여 주고 메뉴로 돌아간다.<br>4a. 빈 칸이 없으면 `LOT_FULL` 메시지를 보여 주고 메뉴로 돌아간다.<br>예외 흐름에서는 상태가 바뀌지 않는다. |
| 사후조건 | 빈 칸이 1 줄고, 그 차량은 주차 중 상태가 된다. |

### UC-04 출차
| 항목 | 내용 |
|---|---|
| 액터 | 관리자 |
| 포함(include) | UC-06 주차 요금 계산 (6.2 요금 규칙을 적용한다) |
| 관련 요구사항 | FR-P07 ~ FR-P10 |
| 사전조건 | 프로그램이 실행 중이다. |
| 기본 흐름 | 1. 관리자가 메뉴에서 출차를 고르고 차량 번호를 입력한다.<br>2. 시스템은 등록된 차량인지 확인한다.<br>3. 시스템은 그 차량의 주차 중인 기록을 찾는다.<br>4. 시스템은 출차 시각이 입차 시각보다 빠르지 않은지 확인한다.<br>5. 시스템은 주차 시간과 요금을 계산해 기록에 저장한다.<br>6. 시스템은 칸을 빈 칸으로 되돌리고 통계에 반영한다.<br>7. 시스템은 주차 시간과 요금을 보여 준다. |
| 예외 흐름 | 2a. 등록되지 않은 차량이면 `NOT_REGISTERED` 메시지를 보여 주고 메뉴로 돌아간다.<br>3a. 주차 중이 아니면 `NOT_PARKED` 메시지를 보여 주고 메뉴로 돌아간다.<br>4a. 출차 시각이 입차 시각보다 빠르면 `INVALID_TIME` 메시지를 보여 주고 메뉴로 돌아간다.<br>예외 흐름에서는 상태가 바뀌지 않는다. |
| 사후조건 | 빈 칸이 1 늘고, 누적 출차 대수가 1, 누적 수입이 요금만큼 늘어난다. |

### UC-07 주차 현황 조회 / UC-08 기록·통계 조회
| 항목 | UC-07 주차 현황 조회 | UC-08 기록·통계 조회 |
|---|---|---|
| 액터 | 관리자 | 관리자 |
| 관련 요구사항 | FR-P11, FR-P12 | FR-P13, FR-P14 |
| 기본 흐름 | 1. 관리자가 현황 조회를 고른다.<br>2. 시스템은 전체 칸 수, 남은 칸 수, 현재 주차 중인 차량 목록(칸 번호 순)을 보여 준다. | 1. 관리자가 기록 조회를 고른다. 차량 번호를 입력하면 그 차량의 기록만 본다.<br>2. 시스템은 입출차 기록(입차 시각 순)과 누적 출차 대수·누적 수입을 보여 준다. |
| 예외 흐름 | 주차 중인 차가 없으면 빈 목록을 보여 준다. | 기록이 없으면 빈 목록을 보여 준다. |
| 사후조건 | 상태가 바뀌지 않는다. | 상태가 바뀌지 않는다. |

## 6. 데이터 규격

### 6.1 기본 데이터
| 데이터 | 자바 타입 | 규칙 | 예시 |
|---|---|---|---|
| 전체 칸 수 | `int` | 1 이상, 기본 20 | `20` |
| 주차 칸 번호 | `int` | 1 ~ 전체 칸 수. 가장 작은 빈 번호부터 배정 | `7` |
| 입차·출차 시각 | `LocalDateTime` | 출차 시각 ≥ 입차 시각. 날짜가 바뀌어도 된다 | `2026-12-01T09:30` |
| 주차 시간 | `long` (분) | 입차~출차 사이의 분, 초 이하는 버림 | `75` |
| 요금 | `int` (원) | 출차 전 0, 출차 후 1,000 이상 | `3500` |
| 누적 출차 대수 | `int` | 0 이상 | `12` |
| 누적 수입 | `long` (원) | 0 이상 | `42000` |
| 차량 번호 | `String` | 프론트엔드(차량 관리)의 데이터 규격을 따른다 | `12가3456` |

### 6.2 요금 규칙
| 항목 | 값 |
|---|---|
| 기본 시간 / 기본 요금 | 30분 / 1,000원 |
| 추가 단위 / 추가 요금 | 10분 / 500원 |
| 자투리 시간 | 10분이 안 되는 시간도 10분으로 친다 (올림) |
| 차종별 차등 | 없음 |

```text
주차 시간(분) = 입차 시각 ~ 출차 시각 사이의 분 (초 이하 버림)
주차 시간 ≤ 30 이면  요금 = 1,000
주차 시간 > 30 이면  요금 = 1,000 + ⌈(주차 시간 − 30) ÷ 10⌉ × 500
```

계산 예: 75분 주차 → 1,000 + ⌈45 ÷ 10⌉ × 500 = 1,000 + 5 × 500 = **3,500원**. 경계값 예시는 9.2에 있다.

### 6.3 주차 기록 (`ParkingRecord`)
| 필드 | 타입 | 입차 직후 | 출차 후 |
|---|---|---|---|
| `vehicle` | `Vehicle` | 입차한 차량 | 그대로 |
| `spaceNumber` | `int` | 배정된 칸 번호 | 그대로 |
| `entryTime` | `LocalDateTime` | 입차 시각 | 그대로 |
| `exitTime` | `LocalDateTime` | `null` | 출차 시각 |
| `fee` | `int` | `0` | 계산된 요금 |

`exitTime`이 `null`이면 주차 중(`isParked()`가 `true`)이다.

## 7. 클래스 설계

### 7.1 클래스 다이어그램
`<<프론트엔드>>`로 표시한 클래스는 프론트엔드(곽경민) 담당이며, 백엔드와 연결되는 부분만 그렸다.

```mermaid
classDiagram
    direction TB
    class ParkingUI {
        <<프론트엔드>>
    }
    class VehicleManager {
        <<프론트엔드>>
        +findVehicle(String plateNumber) Vehicle
    }
    class Vehicle {
        <<프론트엔드>>
        +getPlateNumber() String
    }
    class ParkingManager {
        -VehicleManager vehicleManager
        -ParkingLot lot
        -ParkingFeeCalculator calculator
        -Map~String, ParkingRecord~ parkedRecords
        -List~ParkingRecord~ records
        +ParkingManager(VehicleManager vehicleManager, int capacity)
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
    class ParkingLot {
        -List~ParkingSpace~ spaces
        +ParkingLot(int capacity)
        +findEmptySpace() ParkingSpace
        +getSpace(int number) ParkingSpace
        +getCapacity() int
        +getAvailableCount() int
    }
    class ParkingSpace {
        -int number
        -Vehicle parkedVehicle
        +getNumber() int
        +isEmpty() boolean
        +getParkedVehicle() Vehicle
        +occupy(Vehicle vehicle) void
        +release() void
    }
    class ParkingRecord {
        -Vehicle vehicle
        -int spaceNumber
        -LocalDateTime entryTime
        -LocalDateTime exitTime
        -int fee
        +getVehicle() Vehicle
        +getSpaceNumber() int
        +getEntryTime() LocalDateTime
        +getExitTime() LocalDateTime
        +getFee() int
        +isParked() boolean
        +getParkedMinutes() long
        ~complete(LocalDateTime exitTime, int fee) void
    }
    class ParkingFeeCalculator {
        -int BASE_MINUTES = 30$
        -int BASE_FEE = 1000$
        -int UNIT_MINUTES = 10$
        -int UNIT_FEE = 500$
        +calculate(LocalDateTime entryTime, LocalDateTime exitTime) int
    }
    class ParkingException {
        -ErrorCode code
        +ParkingException(ErrorCode code)
        +getCode() ErrorCode
    }
    class ErrorCode {
        <<enumeration>>
        NOT_REGISTERED
        ALREADY_PARKED
        LOT_FULL
        NOT_PARKED
        INVALID_TIME
        +getMessage() String
    }
    ParkingUI --> ParkingManager : 입출차·조회 요청
    ParkingManager --> VehicleManager : 등록 여부 확인
    ParkingManager *-- ParkingLot
    ParkingManager *-- ParkingFeeCalculator
    ParkingManager "1" *-- "0..*" ParkingRecord
    ParkingLot "1" *-- "1..*" ParkingSpace
    ParkingSpace --> "0..1" Vehicle
    ParkingRecord --> "1" Vehicle
    ParkingManager ..> ParkingException : throws
    ParkingException --> ErrorCode
    Exception <|-- ParkingException
```

### 7.2 클래스별 책임
| 클래스 | 책임 |
|---|---|
| `ParkingManager` | 백엔드의 창구. 입출차 요청을 검사하고, 칸·요금·기록 처리를 다른 클래스에 맡긴다. 통계를 낸다. |
| `ParkingLot` | 주차 칸 전체를 가지고, 빈 칸을 찾아 준다. |
| `ParkingSpace` | 칸 하나. 비었는지, 어떤 차가 서 있는지 안다. |
| `ParkingRecord` | 입차 한 번의 기록을 담는다. |
| `ParkingFeeCalculator` | 요금 규칙을 가지고 요금을 계산한다. |
| `ParkingException` | 업무 규칙 위반을 알리는 예외. 오류 코드를 담는다. |
| `ErrorCode` | 오류 종류와 화면 메시지의 목록. |

### 7.3 백엔드 내부 메서드
프론트엔드는 호출하지 않는 메서드다.

| 메서드 | 하는 일 | 규칙 |
|---|---|---|
| `ParkingLot(int capacity)` | 1번 ~ capacity번 칸을 만든다 | capacity < 1이면 `IllegalArgumentException` |
| `ParkingSpace ParkingLot.findEmptySpace()` | 번호가 가장 작은 빈 칸을 찾는다 | 빈 칸이 없으면 `null` |
| `ParkingSpace ParkingLot.getSpace(int number)` | 번호로 칸을 찾는다 | 범위 밖이면 `IllegalArgumentException` |
| `void ParkingSpace.occupy(Vehicle vehicle)` | 칸에 차를 세운다 | 이미 차가 있으면 `IllegalStateException` |
| `void ParkingSpace.release()` | 칸을 비운다 | — |
| `int ParkingFeeCalculator.calculate(LocalDateTime entryTime, LocalDateTime exitTime)` | 6.2 규칙으로 요금을 계산한다 | 출차 시각이 입차 시각보다 빠르면 `IllegalArgumentException` |
| `void ParkingRecord.complete(LocalDateTime exitTime, int fee)` | 출차 시각과 요금을 기록에 채운다 | `ParkingManager`만 호출한다 |

## 8. 인터페이스 규약

### 8.1 백엔드가 제공하는 메서드 (프론트엔드가 호출)
모두 `ParkingManager`의 public 메서드다.

| 메서드 | 하는 일 | 돌려주는 값 | 실패하면 |
|---|---|---|---|
| `ParkingManager(VehicleManager vehicleManager, int capacity)` | 백엔드를 만든다. 칸 capacity개를 준비한다 | — | `vehicleManager`가 `null`이거나 capacity < 1이면 `IllegalArgumentException` |
| `ParkingRecord enter(String plateNumber, LocalDateTime entryTime)` | 입차 | 칸 번호·입차 시각이 담긴 기록 | `ParkingException` (8.2) |
| `ParkingRecord exit(String plateNumber, LocalDateTime exitTime)` | 출차 | 출차 시각·요금이 담긴 기록 | `ParkingException` (8.2) |
| `int getCapacity()` | 전체 칸 수 | 예: `20` | — |
| `int getAvailableCount()` | 남은 빈 칸 수 | 0 ~ 전체 칸 수 | — |
| `List<ParkingRecord> getParkedRecords()` | 현재 주차 중인 기록 | 칸 번호 순 목록 (없으면 빈 목록) | — |
| `List<ParkingRecord> getAllRecords()` | 전체 입출차 기록 | 입차 시각 순 목록 (없으면 빈 목록) | — |
| `List<ParkingRecord> getRecordsByPlate(String plateNumber)` | 한 차량의 기록 | 입차 시각 순 목록 (없으면 빈 목록) | — |
| `int getTotalExitCount()` | 누적 출차 대수 | 0 이상 | — |
| `long getTotalRevenue()` | 누적 요금 수입(원) | 0 이상 | — |

공통 규칙
- 돌려주는 목록은 복사본이다. 받은 쪽에서 고쳐도 백엔드 데이터는 바뀌지 않는다.
- 인자로 `null`을 넘기면 `IllegalArgumentException`이 난다.
- 프론트엔드는 `ParkingRecord`의 getter(`getVehicle`, `getSpaceNumber`, `getEntryTime`, `getExitTime`, `getFee`, `isParked`, `getParkedMinutes`)로 값을 읽기만 한다.

### 8.2 핵심 메서드 상세 계약

#### `ParkingRecord enter(String plateNumber, LocalDateTime entryTime) throws ParkingException`
| 항목 | 내용 |
|---|---|
| 사전조건 | `plateNumber`와 `entryTime`이 `null`이 아니다. |
| 검사 순서 | ① 등록된 차량인가? 아니면 `NOT_REGISTERED`<br>② 이미 주차 중인가? 그렇다면 `ALREADY_PARKED`<br>③ 빈 칸이 있는가? 없으면 `LOT_FULL` |
| 성공하면 | 번호가 가장 작은 빈 칸을 차지하고, 새 `ParkingRecord`(칸 번호, 입차 시각, `exitTime = null`, `fee = 0`)를 만들어 돌려준다. |
| 사후조건 | 빈 칸 수가 1 줄고, `getParkedRecords()`에 이 기록이 나타난다. |
| 실패하면 | 아무 상태도 바뀌지 않는다. |

#### `ParkingRecord exit(String plateNumber, LocalDateTime exitTime) throws ParkingException`
| 항목 | 내용 |
|---|---|
| 사전조건 | `plateNumber`와 `exitTime`이 `null`이 아니다. |
| 검사 순서 | ① 등록된 차량인가? 아니면 `NOT_REGISTERED`<br>② 주차 중인가? 아니면 `NOT_PARKED`<br>③ `exitTime`이 입차 시각보다 빠르지 않은가? 빠르면 `INVALID_TIME` |
| 성공하면 | 요금을 계산해 기록에 출차 시각과 요금을 채우고, 칸을 비운 뒤 그 기록을 돌려준다. |
| 사후조건 | 빈 칸 수가 1 늘고, 누적 출차 대수가 1, 누적 수입이 요금만큼 늘어난다. |
| 실패하면 | 아무 상태도 바뀌지 않는다. |

### 8.3 백엔드가 프론트엔드에 요구하는 메서드
| 클래스 | 메서드 | 백엔드가 기대하는 동작 |
|---|---|---|
| `VehicleManager` | `Vehicle findVehicle(String plateNumber)` | 등록된 차량이면 그 `Vehicle`, 아니면 `null`을 돌려준다. |
| `Vehicle` | `String getPlateNumber()` | 차량 번호를 돌려준다. (실제 이름은 `Vehicle.java`를 따른다) |

### 8.4 오류 처리 정책
1. 업무 규칙 위반(만차 등)은 `ParkingException`을 던진다. `ParkingException`은 `Exception`을 상속한 검사 예외(checked exception)이므로, 호출하는 쪽은 반드시 `try-catch`로 처리한다.
2. 오류 종류는 `getCode()`(`ErrorCode`)로, 화면에 보여 줄 문구는 `getMessage()`로 얻는다.
3. 호출 규칙 위반(`null` 전달, 범위 밖 칸 번호 등)은 `IllegalArgumentException`을 던진다. 이것은 프로그램 버그로 보고, 정상 사용 중에는 일어나지 않게 한다.
4. 실패한 요청은 상태를 바꾸지 않는다.
5. 프론트엔드는 `ParkingException`을 잡으면 메시지를 출력하고 메뉴로 돌아간다.

| 오류 코드 | 발생 메서드 | 상황 | 화면 메시지 (`getMessage()`) |
|---|---|---|---|
| `NOT_REGISTERED` | `enter`, `exit` | 등록되지 않은 차량 번호 | 등록되지 않은 차량입니다. 먼저 차량을 등록해 주세요. |
| `ALREADY_PARKED` | `enter` | 이미 주차 중인 차량 | 이미 주차 중인 차량입니다. |
| `LOT_FULL` | `enter` | 빈 칸이 없음 | 만차입니다. 빈 자리가 없습니다. |
| `NOT_PARKED` | `exit` | 주차 중이 아닌 차량 | 입차 기록이 없는 차량입니다. |
| `INVALID_TIME` | `exit` | 출차 시각이 입차 시각보다 빠름 | 출차 시각이 입차 시각보다 빠를 수 없습니다. |

프론트엔드 사용 예:
```java
try {
    ParkingRecord record = parkingManager.exit(plateNumber, exitTime);
    System.out.println("주차 시간 " + record.getParkedMinutes() + "분, 요금 " + record.getFee() + "원");
} catch (ParkingException e) {
    System.out.println(e.getMessage());
}
```

### 8.5 객체 생성
`Main`에서 백엔드는 다음과 같이 만든다. `ParkingLot`과 `ParkingFeeCalculator`는 `ParkingManager`가 안에서 만든다.

```java
VehicleManager vehicleManager = new VehicleManager();
ParkingManager parkingManager = new ParkingManager(vehicleManager, 20);
```

### 8.6 호출 순서

입차

```mermaid
sequenceDiagram
    actor Admin as 관리자
    participant UI as ParkingUI
    participant PM as ParkingManager
    participant VM as VehicleManager
    participant Lot as ParkingLot
    Admin->>UI: 입차 선택, 차량 번호 입력
    UI->>PM: enter(plateNumber, entryTime)
    PM->>VM: findVehicle(plateNumber)
    VM-->>PM: Vehicle 또는 null
    alt 미등록 차량
        PM-->>UI: ParkingException(NOT_REGISTERED)
    else 이미 주차 중
        PM-->>UI: ParkingException(ALREADY_PARKED)
    else 입차 가능
        PM->>Lot: findEmptySpace()
        Lot-->>PM: ParkingSpace 또는 null
        alt 빈 칸 없음
            PM-->>UI: ParkingException(LOT_FULL)
        else 빈 칸 있음
            PM->>PM: 칸 차지(occupy), ParkingRecord 생성
            PM-->>UI: ParkingRecord
        end
    end
    UI-->>Admin: 결과 출력 (칸 번호 또는 오류 메시지)
```

출차

```mermaid
sequenceDiagram
    actor Admin as 관리자
    participant UI as ParkingUI
    participant PM as ParkingManager
    participant VM as VehicleManager
    participant Fee as ParkingFeeCalculator
    participant Lot as ParkingLot
    Admin->>UI: 출차 선택, 차량 번호 입력
    UI->>PM: exit(plateNumber, exitTime)
    PM->>VM: findVehicle(plateNumber)
    VM-->>PM: Vehicle 또는 null
    alt 미등록 차량
        PM-->>UI: ParkingException(NOT_REGISTERED)
    else 주차 중 아님
        PM-->>UI: ParkingException(NOT_PARKED)
    else 출차 시각이 입차 시각보다 빠름
        PM-->>UI: ParkingException(INVALID_TIME)
    else 출차 가능
        PM->>Fee: calculate(entryTime, exitTime)
        Fee-->>PM: 요금
        PM->>PM: 기록 완료(complete)
        PM->>Lot: getSpace(spaceNumber).release()
        PM-->>UI: ParkingRecord (요금 포함)
    end
    UI-->>Admin: 결과 출력 (주차 시간·요금 또는 오류 메시지)
```

## 9. 테스트

### 9.1 기능 테스트
준비: 칸 20개(T-07만 2개), 등록 차량 A=`12가3456`, B=`34나5678`, C=`56다7890`, 미등록 차량 X=`99하9999`. 날짜는 2026-12-01.

| ID | 상황 | 입력 | 기대 결과 |
|---|---|---|---|
| T-01 | 처음 상태 | `new ParkingManager(vm, 20)` | 전체 칸 20, 빈 칸 20 |
| T-02 | 정상 입차 | A를 09:00에 입차 | 1번 칸 배정, 빈 칸 19, `isParked()` = `true` |
| T-03 | 정상 출차 | T-02에 이어 A를 10:15에 출차 | 주차 75분, 요금 3,500원, 빈 칸 20, 누적 출차 1, 누적 수입 3,500 |
| T-04 | 목록 조회 | A 09:00, B 09:10 입차 | `getParkedRecords()` = [1번 A, 2번 B], `getRecordsByPlate(A)` 1건 |
| T-05 | 미등록 차량 입차 | X 입차 | `NOT_REGISTERED`, 빈 칸 수 그대로 |
| T-06 | 중복 입차 | A 입차 후 A 다시 입차 | `ALREADY_PARKED` |
| T-07 | 만차 | 칸 2개로 만들고 A, B 입차 후 C 입차 | `LOT_FULL` |
| T-08 | 미등록 차량 출차 | X 출차 | `NOT_REGISTERED` |
| T-09 | 입차하지 않은 차량 출차 | 입차하지 않은 B 출차 | `NOT_PARKED` |
| T-10 | 출차 시각 오류 | A 09:00 입차, 08:59 출차 | `INVALID_TIME`, A는 계속 주차 중 |
| T-11 | 칸 재사용 | A·B 입차(1·2번) → A 출차 → C 입차 | C는 1번 칸 |
| T-12 | 목록 보호 | `getParkedRecords()`로 받은 목록을 비움(`clear`) | 다시 조회하면 원래 목록이 나온다 |

### 9.2 요금 계산 테스트 (경계값)
| ID | 입차 | 출차 | 주차 시간 | 기대 요금 |
|---|---|---|---|---|
| T-13 | 09:00 | 09:00 | 0분 | 1,000원 |
| T-14 | 09:00 | 09:30 | 30분 | 1,000원 |
| T-15 | 09:00 | 09:31 | 31분 | 1,500원 |
| T-16 | 09:00 | 09:40 | 40분 | 1,500원 |
| T-17 | 09:00 | 09:41 | 41분 | 2,000원 |
| T-18 | 09:00 | 10:15 | 75분 | 3,500원 |
| T-19 | 09:00 | 11:00 | 120분 | 5,500원 |
| T-20 | 12-01 23:50 | 12-02 00:20 | 30분 | 1,000원 (날짜가 바뀌어도 계산된다) |
