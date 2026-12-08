import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 백엔드의 창구. 프론트엔드(ParkingUI)는 이 클래스의 public 메서드만 호출한다.
 * 입출차 요청을 검사한 뒤 칸 관리는 ParkingLot, 요금은 ParkingFeeCalculator, 기록은 ParkingRecord에 맡긴다.
 * 차량이 등록되어 있는지는 프론트엔드의 VehicleManager에 묻는다. (SRS_backend.md 2.1, 8장)
 *
 * <p>지키는 규칙</p>
 * <ul>
 *   <li>업무 규칙 위반(미등록 차량, 만차 등)은 IllegalStateException으로 알린다.
 *       getMessage()에 화면에 그대로 보여 줄 문구가 들어 있다. 문구 목록은 아래 MSG_ 상수다.</li>
 *   <li>실패한 요청은 아무 상태도 바꾸지 않는다. 모든 검사를 마친 뒤에만 칸·기록·통계를 바꾼다. (NFR-P01)</li>
 *   <li>돌려주는 목록은 복사본이다. 받은 쪽에서 고쳐도 백엔드 데이터는 바뀌지 않는다. (NFR-P03)</li>
 *   <li>현재 시각을 직접 읽지 않고, 입차·출차 시각을 인자로 받는다. (NFR-P04)</li>
 *   <li>인자로 null을 넘기면 IllegalArgumentException이 난다. (프로그램 버그로 본다)</li>
 * </ul>
 *
 * <pre>
 * VehicleManager vehicleManager = new VehicleManager();
 * ParkingManager parkingManager = new ParkingManager(vehicleManager, 20);
 *
 * try {
 *     ParkingRecord record = parkingManager.exit(plateNumber, exitTime);
 *     System.out.println("요금 " + record.getFee() + "원");
 * } catch (IllegalStateException e) {
 *     System.out.println(e.getMessage());   // 예: "입차 기록이 없는 차량입니다."
 * }
 * </pre>
 *
 * @author 장민석
 */
public class ParkingManager {
    // ── 업무 오류 메시지. IllegalStateException의 getMessage()로 그대로 나간다. ──
    /** 등록되지 않은 차량 번호로 입차·출차를 요청함 */
    public static final String MSG_NOT_REGISTERED = "등록되지 않은 차량입니다. 먼저 차량을 등록해 주세요.";
    /** 이미 주차 중인 차량이 다시 입차를 요청함 */
    public static final String MSG_ALREADY_PARKED = "이미 주차 중인 차량입니다.";
    /** 빈 칸이 하나도 없음 (만차) */
    public static final String MSG_LOT_FULL = "만차입니다. 빈 자리가 없습니다.";
    /** 주차 중이 아닌 차량이 출차를 요청함 */
    public static final String MSG_NOT_PARKED = "입차 기록이 없는 차량입니다.";
    /** 출차 시각이 입차 시각보다 빠름 */
    public static final String MSG_INVALID_TIME = "출차 시각이 입차 시각보다 빠를 수 없습니다.";

    private final VehicleManager vehicleManager;
    private final ParkingLot lot;
    private final ParkingFeeCalculator calculator;

    // 차량 번호 → 지금 주차 중인 기록.
    // 키는 사용자가 입력한 글자가 아니라 Vehicle.getPlateNumber()로 얻은 번호를 쓴다.
    // (입력에 공백이 섞여도 같은 차를 같은 키로 찾기 위해서)
    private final Map<String, ParkingRecord> parkedRecords;

    // 지금까지의 모든 기록. 항상 입차 시각 순서로 줄 세워 둔다.
    private final List<ParkingRecord> records;

    private int totalExitCount;   // 누적 출차 대수
    private long totalRevenue;    // 누적 요금 수입(원)

    /**
     * 백엔드를 만들고 칸 capacity개를 준비한다. (FR-P01)
     *
     * @param vehicleManager 차량 등록 여부를 물어볼 곳 (Main에서 만든 것과 같은 객체)
     * @param capacity       전체 칸 수 (1 이상, 기본 20)
     * @throws IllegalArgumentException vehicleManager가 null이거나 capacity가 1보다 작을 때
     */
    public ParkingManager(VehicleManager vehicleManager, int capacity) {
        if (vehicleManager == null) {
            throw new IllegalArgumentException("vehicleManager는 null일 수 없습니다.");
        }
        this.vehicleManager = vehicleManager;
        this.lot = new ParkingLot(capacity);          // capacity < 1이면 여기서 예외가 난다
        this.calculator = new ParkingFeeCalculator();
        this.parkedRecords = new HashMap<>();
        this.records = new ArrayList<>();
        this.totalExitCount = 0;
        this.totalRevenue = 0;
    }

    /**
     * 입차: 번호가 가장 작은 빈 칸을 배정하고 입차 기록을 만든다. (FR-P02 ~ FR-P06)
     *
     * <p>검사 순서: ① 등록된 차량인가 → ② 이미 주차 중인가 → ③ 빈 칸이 있는가</p>
     *
     * @param plateNumber 차량 번호
     * @param entryTime   입차 시각
     * @return 칸 번호와 입차 시각이 담긴 기록 (exitTime = null, fee = 0)
     * @throws IllegalStateException    MSG_NOT_REGISTERED, MSG_ALREADY_PARKED, MSG_LOT_FULL 중 하나.
     *                                  이때는 아무 상태도 바뀌지 않는다.
     * @throws IllegalArgumentException plateNumber나 entryTime이 null일 때
     */
    public ParkingRecord enter(String plateNumber, LocalDateTime entryTime) {
        requireNonNull(plateNumber, "plateNumber");
        requireNonNull(entryTime, "entryTime");

        // ── 1단계: 검사만 한다. 여기서는 아무것도 바꾸지 않는다. ──
        Vehicle vehicle = vehicleManager.findVehicle(plateNumber);
        if (vehicle == null) {
            throw new IllegalStateException(MSG_NOT_REGISTERED);    // FR-P02
        }
        String plate = vehicle.getPlateNumber();
        if (parkedRecords.containsKey(plate)) {
            throw new IllegalStateException(MSG_ALREADY_PARKED);    // FR-P03
        }
        ParkingSpace space = lot.findEmptySpace();                 // FR-P04
        if (space == null) {
            throw new IllegalStateException(MSG_LOT_FULL);          // FR-P05
        }

        // ── 2단계: 검사를 모두 통과했으니 이제 상태를 바꾼다. ──
        ParkingRecord record = new ParkingRecord(vehicle, space.getNumber(), entryTime);
        space.occupy(vehicle);
        parkedRecords.put(plate, record);
        addInEntryOrder(record);
        return record;                                             // FR-P06
    }

    /**
     * 출차: 요금을 계산해 기록에 채우고, 칸을 비운다. (FR-P07 ~ FR-P10)
     *
     * <p>검사 순서: ① 등록된 차량인가 → ② 주차 중인가 → ③ 출차 시각이 입차 시각보다 빠르지 않은가</p>
     *
     * @param plateNumber 차량 번호
     * @param exitTime    출차 시각 (입차 시각과 같거나 늦어야 함)
     * @return 출차 시각과 요금이 채워진 기록
     * @throws IllegalStateException    MSG_NOT_REGISTERED, MSG_NOT_PARKED, MSG_INVALID_TIME 중 하나.
     *                                  이때는 아무 상태도 바뀌지 않는다.
     * @throws IllegalArgumentException plateNumber나 exitTime이 null일 때
     */
    public ParkingRecord exit(String plateNumber, LocalDateTime exitTime) {
        requireNonNull(plateNumber, "plateNumber");
        requireNonNull(exitTime, "exitTime");

        // ── 1단계: 검사만 한다. ──
        Vehicle vehicle = vehicleManager.findVehicle(plateNumber);
        if (vehicle == null) {
            throw new IllegalStateException(MSG_NOT_REGISTERED);    // FR-P07
        }
        String plate = vehicle.getPlateNumber();
        ParkingRecord record = parkedRecords.get(plate);
        if (record == null) {
            throw new IllegalStateException(MSG_NOT_PARKED);        // FR-P07
        }
        if (exitTime.isBefore(record.getEntryTime())) {
            throw new IllegalStateException(MSG_INVALID_TIME);      // FR-P08
        }
        int fee = calculator.calculate(record.getEntryTime(), exitTime);   // FR-P10

        // ── 2단계: 상태를 바꾼다. ── (FR-P09)
        record.complete(exitTime, fee);
        lot.getSpace(record.getSpaceNumber()).release();
        parkedRecords.remove(plate);
        totalExitCount++;
        totalRevenue += fee;
        return record;
    }

    /** 전체 칸 수. (FR-P11) */
    public int getCapacity() {
        return lot.getCapacity();
    }

    /** 남은 빈 칸 수, 0 ~ 전체 칸 수. (FR-P11) */
    public int getAvailableCount() {
        return lot.getAvailableCount();
    }

    /**
     * 현재 주차 중인 기록을 칸 번호 순으로 돌려준다. 없으면 빈 목록. (FR-P12)
     *
     * @return 복사본 목록
     */
    public List<ParkingRecord> getParkedRecords() {
        List<ParkingRecord> result = new ArrayList<>();
        // 1번 칸부터 차례로 둘러보며 차가 서 있는 칸의 기록을 담는다. 그래서 칸 번호 순이 된다.
        for (int number = 1; number <= lot.getCapacity(); number++) {
            ParkingSpace space = lot.getSpace(number);
            if (!space.isEmpty()) {
                result.add(parkedRecords.get(space.getParkedVehicle().getPlateNumber()));
            }
        }
        return result;
    }

    /**
     * 전체 입출차 기록을 입차 시각 순으로 돌려준다. 없으면 빈 목록. (FR-P13)
     *
     * @return 복사본 목록
     */
    public List<ParkingRecord> getAllRecords() {
        return new ArrayList<>(records);
    }

    /**
     * 한 차량의 입출차 기록을 입차 시각 순으로 돌려준다. (FR-P13)
     * 기록이 없거나, 등록되지 않았거나, 형식이 틀린 번호면 빈 목록을 돌려준다.
     *
     * @param plateNumber 차량 번호
     * @return 복사본 목록
     */
    public List<ParkingRecord> getRecordsByPlate(String plateNumber) {
        requireNonNull(plateNumber, "plateNumber");
        List<ParkingRecord> result = new ArrayList<>();

        Vehicle vehicle = vehicleManager.findVehicle(plateNumber);
        if (vehicle == null) {
            return result;
        }
        String plate = vehicle.getPlateNumber();
        for (ParkingRecord record : records) {      // records가 입차 시각 순이므로 결과도 입차 시각 순
            if (plate.equals(record.getVehicle().getPlateNumber())) {
                result.add(record);
            }
        }
        return result;
    }

    /** 누적 출차 대수. (FR-P14) */
    public int getTotalExitCount() {
        return totalExitCount;
    }

    /** 누적 요금 수입(원). (FR-P14) */
    public long getTotalRevenue() {
        return totalRevenue;
    }

    /**
     * 새 기록을 입차 시각 순서가 깨지지 않는 자리에 끼워 넣는다. 시각이 같으면 먼저 들어온 기록이 앞에 온다.
     * (시연 때 시각을 직접 입력하면, 나중에 입력한 차의 입차 시각이 더 이를 수도 있기 때문이다.)
     */
    private void addInEntryOrder(ParkingRecord record) {
        int index = records.size();   // 맨 뒤 자리에서 출발해서
        // 바로 앞 기록이 나보다 늦게 들어왔으면 한 칸씩 앞으로 간다.
        while (index > 0 && records.get(index - 1).getEntryTime().isAfter(record.getEntryTime())) {
            index--;
        }
        records.add(index, record);
    }

    private static void requireNonNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + "은(는) null일 수 없습니다.");
        }
    }
}
