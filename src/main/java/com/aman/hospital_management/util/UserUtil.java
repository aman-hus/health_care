package com.aman.hospital_management.util;
import com.aman.hospital_management.model.Availability;

public class UserUtil {

    public static boolean isAvailable(Availability availability) {
        return availability == Availability.TRUE;
    }
}
