package com.example.demo;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class UserService {

    private static final String FILE_PATH = "users.txt";

    public UserService() {
        initFile();
    }

    private void initFile() {
        File file = new File(FILE_PATH);
        if (!file.exists()) {
            List<String> defaultUsers = List.of(
                    "admin,admin123,admin",
                    "ashikul,ashikul123,user"
            );
            try {
                Files.write(Paths.get(FILE_PATH), defaultUsers);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public UserModel login(String username, String password) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(FILE_PATH));

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;

            String[] parts = line.split(",");
            if (parts.length != 3) continue;

            if (parts[0].trim().equals(username) && parts[1].trim().equals(password)) {
                return new UserModel(parts[0].trim(), parts[2].trim());
            }
        }
        return null;
    }
}