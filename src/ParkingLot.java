import java.util.ArrayList;
import java.util.List;

/**
 * 주차장 전체. 주차 칸들을 가지고 있고, 빈 칸을 찾아 준다.
 * (SRS_backend.md 7.2, 7.3 / FR-P01, FR-P04, FR-P11)
 *
 * @author 장민석
 */
public class ParkingLot {
    // spaces.get(0)이 1번 칸, spaces.get(1)이 2번 칸 ... 순서로 들어 있다.
    private final List<ParkingSpace> spaces;

    /**
     * 1번부터 capacity번까지 칸을 만든다. (FR-P01)
     *
     * @param capacity 전체 칸 수 (1 이상)
     * @throws IllegalArgumentException capacity가 1보다 작을 때
     */
    public ParkingLot(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("주차 칸 수는 1 이상이어야 합니다: " + capacity);
        }
        spaces = new ArrayList<>(capacity);
        for (int number = 1; number <= capacity; number++) {
            spaces.add(new ParkingSpace(number));
        }
    }

    /**
     * 번호가 가장 작은 빈 칸을 찾는다. (FR-P04)
     *
     * @return 빈 칸. 빈 칸이 없으면(만차) null
     */
    public ParkingSpace findEmptySpace() {
        // 1번 칸부터 차례로 보다가 처음 만나는 빈 칸을 돌려준다.
        for (ParkingSpace space : spaces) {
            if (space.isEmpty()) {
                return space;
            }
        }
        return null;
    }

    /**
     * 번호로 칸을 찾는다.
     *
     * @param number 칸 번호 (1 ~ 전체 칸 수)
     * @throws IllegalArgumentException 범위 밖 번호일 때
     */
    public ParkingSpace getSpace(int number) {
        if (number < 1 || number > spaces.size()) {
            throw new IllegalArgumentException("없는 칸 번호입니다: " + number);
        }
        return spaces.get(number - 1);
    }

    /** 전체 칸 수를 돌려준다. */
    public int getCapacity() {
        return spaces.size();
    }

    /** 남은 빈 칸 수를 돌려준다. */
    public int getAvailableCount() {
        int count = 0;
        for (ParkingSpace space : spaces) {
            if (space.isEmpty()) {
                count++;
            }
        }
        return count;
    }
}
