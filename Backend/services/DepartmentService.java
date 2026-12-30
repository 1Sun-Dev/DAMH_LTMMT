package services;

import constants.AppError;
import constants.Errors;
import entities.Department;
import entities.User;
import models.DepartmentModel;
import utils.TextUtil;

/** Quản lý thêm, đổi tên, ẩn phòng ban. Không có xóa, vì cuộc chat cũ còn trỏ tới phòng đó. */
public final class DepartmentService {
    private DepartmentService() {}

    public static void create(User user, String name) {
        checkNameFree(name, null);
        String id = newId(name);
        DepartmentModel.add(id, name, false);
        DepartmentModel.save();

        AuditService.write(user, "Thêm phòng " + name);
        NotifyService.departments();
    }

    public static void rename(User user, String id, String name) {
        Department department = find(id);
        checkNameFree(name, department);
        String oldName = department.name;
        department.name = name;
        DepartmentModel.save();

        AuditService.write(user, "Đổi tên phòng " + oldName + " thành " + name);
        NotifyService.departments();
        // Khách đang chờ thấy tên phòng trên màn, nên phải báo lại
        NotifyService.queues();
    }

    /** Ẩn thì khách mới không vào được nữa. Cuộc đang chờ, đang chat ở phòng đó vẫn tiếp tục bình thường. */
    public static void setHidden(User user, String id, boolean hidden) {
        Department department = find(id);
        if (hidden && isLastVisible(department)) {
            throw new AppError(Errors.LAST_DEPARTMENT);
        }
        department.hidden = hidden;
        DepartmentModel.save();

        String action = hidden ? "Ẩn phòng " : "Hiện lại phòng ";
        AuditService.write(user, action + department.name);
        NotifyService.departments();
    }

    private static Department find(String id) {
        Department department = DepartmentModel.findById(id);
        if (department == null) {
            throw new AppError(Errors.DEPARTMENT_INVALID);
        }
        return department;
    }

    /** "ky thuat" với "Kỹ thuật" coi như trùng, để khách không phân vân giữa hai phòng. self là phòng đang đổi tên. */
    private static void checkNameFree(String name, Department self) {
        String wanted = TextUtil.plain(name);
        for (Department other : DepartmentModel.findAll()) {
            if (other == self) {
                continue;
            }
            if (TextUtil.plain(other.name).equals(wanted)) {
                throw new AppError(Errors.DEPARTMENT_TAKEN);
            }
        }
    }

    /** Mã phòng lấy từ tên: "Đổi trả" -> "doi-tra". Trùng mã cũ thì thêm số phía sau. */
    private static String newId(String name) {
        String base = TextUtil.slug(name);
        if (base.isEmpty()) {
            base = "phong";
        }
        String id = base;
        int number = 2;
        while (DepartmentModel.exists(id)) {
            id = base + "-" + number;
            number = number + 1;
        }
        return id;
    }

    private static boolean isLastVisible(Department department) {
        for (Department other : DepartmentModel.findAll()) {
            if (other != department && !other.hidden) {
                return false;
            }
        }
        return true;
    }
}
